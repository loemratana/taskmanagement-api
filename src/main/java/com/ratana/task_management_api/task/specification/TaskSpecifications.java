package com.ratana.task_management_api.task.specification;

import java.time.LocalDate;
import java.time.ZoneId;
import com.ratana.task_management_api.task.dto.request.TaskFilterRequest;
import com.ratana.task_management_api.task.enums.Priority;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.task.enums.ViewScope;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.entity.TaskAssignment;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Builds JPA specs so list queries enforce view scope in the DB (not in memory).
 */
public final class TaskSpecifications {

    private TaskSpecifications() {}

    public static Specification<Task> visibleTo(UserPrincipal actor, ViewScope scope,
                                                Collection<UUID> teamMemberIds) {
        return (root, query, cb) -> {
            // Fetch joins only for entity queries: a COUNT or GROUP BY query must not fetch.
            if (query != null && query.getResultType() == Task.class) {
                root.fetch("department", JoinType.LEFT);
                root.fetch("assignee", JoinType.LEFT);
                root.fetch("creator", JoinType.LEFT);
                query.distinct(true);
            }

            UUID actorId = actor.getId();

            return switch (scope) {
                case ALL -> cb.conjunction();
                case DEPARTMENT -> {
                    if (actor.getDepartmentId() == null) {
                        yield cb.disjunction(); // no department → see nothing via this scope
                    }
                    yield cb.equal(root.get("department").get("id"), actor.getDepartmentId());
                }
                case TEAM -> {
                    List<Predicate> teamPredicates = new ArrayList<>();
                    teamPredicates.add(cb.equal(root.get("assignee").get("id"), actorId));
                    teamPredicates.add(cb.equal(root.get("creator").get("id"), actorId));
                    if (teamMemberIds != null && !teamMemberIds.isEmpty()) {
                        teamPredicates.add(root.get("assignee").get("id").in(teamMemberIds));
                    }
                    if (query != null) {
                        teamPredicates.add(isCollaborator(root, query, cb, actorId));
                    }
                    yield cb.or(teamPredicates.toArray(Predicate[]::new));
                }
                case OWN -> {
                    List<Predicate> ownPredicates = new ArrayList<>();
                    ownPredicates.add(cb.equal(root.get("assignee").get("id"), actorId));
                    ownPredicates.add(cb.equal(root.get("creator").get("id"), actorId));
                    if (query != null) {
                        ownPredicates.add(isCollaborator(root, query, cb, actorId));
                    }
                    yield cb.or(ownPredicates.toArray(Predicate[]::new));
                }
            };
        };
    }

    /**
     * Actor is an additional assignee (task_assignments). Matches Task.isAssignee, so a collaborator
     * who can open a task by id also finds it in the list (DEF-13).
     */
    private static Predicate isCollaborator(Root<Task> root, CriteriaQuery<?> query, CriteriaBuilder cb, UUID actorId) {
        Subquery<UUID> collaboration = query.subquery(UUID.class);
        Root<TaskAssignment> assignment = collaboration.from(TaskAssignment.class);
        collaboration.select(assignment.get("id"))
                .where(cb.equal(assignment.get("task"), root),
                        cb.equal(assignment.get("user").get("id"), actorId));
        return cb.exists(collaboration);
    }

    public static Specification<Task> withStatus(TaskStatus status) {
        return (root, query, cb) -> status == null
                ? cb.conjunction()
                : cb.equal(root.get("status"), status);
    }

    public static Specification<Task> withKeyword(String keyword) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(keyword)) {
                return cb.conjunction();
            }
            String like = "%" + keyword.trim().toLowerCase() + "%";
            return cb.or(
                    cb.like(cb.lower(root.get("title")), like),
                    cb.like(cb.lower(root.get("description")), like)
            );
        };
    }

    public static Specification<Task> activeOnly() {
        return (root, query, cb) -> cb.isTrue(root.get("active"));
    }

    /** Excludes group-task parents, whose work is counted through their member subtasks. */
    public static Specification<Task> notGroupTask() {
        return (root, query, cb) -> cb.isFalse(root.get("groupTask"));
    }

    public static Specification<Task> withPriority(Priority priority) {
        return (root, query, cb) -> priority == null
                ? cb.conjunction()
                : cb.equal(root.get("priority"), priority);
    }

    public static Specification<Task> withDepartment(UUID departmentId) {
        return (root, query, cb) -> departmentId == null
                ? cb.conjunction()
                : cb.equal(root.get("department").get("id"), departmentId);
    }

    /** Primary assignee or collaborator (task_assignments) — same rule as Task.isAssignee. */
    public static Specification<Task> withAssignee(UUID assigneeId) {
        return (root, query, cb) -> {
            if (assigneeId == null) {
                return cb.conjunction();
            }
            Predicate primary = cb.equal(root.get("assignee").get("id"), assigneeId);
            return query == null ? primary : cb.or(primary, isCollaborator(root, query, cb, assigneeId));
        };
    }

    /** The primary assignee holds this position. Unassigned tasks never match. */
    public static Specification<Task> withAssigneePosition(UUID positionId) {
        return (root, query, cb) -> positionId == null
                ? cb.conjunction()
                : cb.equal(root.join("assignee", JoinType.LEFT).get("position").get("id"), positionId);
    }

    public static Specification<Task> statusIn(Collection<TaskStatus> statuses) {
        return (root, query, cb) -> statuses == null || statuses.isEmpty()
                ? cb.conjunction()
                : root.get("status").in(statuses);
    }

    /**
     * Created within [from, to], both days inclusive and either end open, with day boundaries in
     * {@code zone} (the business timezone, not UTC). A range that ends before it starts matches nothing.
     */
    public static Specification<Task> createdBetween(LocalDate from, LocalDate to, ZoneId zone) {
        return (root, query, cb) -> {
            if (from == null && to == null) {
                return cb.conjunction();
            }
            if (from != null && to != null && to.isBefore(from)) {
                return cb.disjunction();
            }
            List<Predicate> predicates = new ArrayList<>();
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from.atStartOfDay(zone).toInstant()));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), to.plusDays(1).atStartOfDay(zone).toInstant()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * The tasks the manager KPI counts: top-level tasks and group-task members (each member subtask is one
     * person's task), never the group parent itself (a container: counting it too would count the work
     * twice), and never CANCELLED.
     */
    public static Specification<Task> countedInKpi() {
        return (root, query, cb) -> {
            jakarta.persistence.criteria.Join<Task, Task> parent = root.join("parentTask", JoinType.LEFT);
            return cb.and(
                    cb.isFalse(root.get("groupTask")),
                    cb.or(cb.isNull(parent.get("id")), cb.isTrue(parent.get("groupTask"))),
                    cb.notEqual(root.get("status"), TaskStatus.CANCELLED));
        };
    }

    /** Loads the assignee and their position with the tasks (entity queries only; a COUNT must not fetch). */
    public static Specification<Task> fetchAssigneeWithPosition() {
        return (root, query, cb) -> {
            if (query != null && query.getResultType() == Task.class) {
                root.fetch("assignee", JoinType.LEFT).fetch("position", JoinType.LEFT);
            }
            return cb.conjunction();
        };
    }

    /** Matches nothing: for a scope that resolves to no tasks. */
    public static Specification<Task> none() {
        return (root, query, cb) -> cb.disjunction();
    }

    public static Specification<Task> withCreator(UUID creatorId) {
        return (root, query, cb) -> creatorId == null
                ? cb.conjunction()
                : cb.equal(root.get("creator").get("id"), creatorId);
    }

    public static Specification<Task> withAssignedBy(UUID assignerId) {
        return (root, query, cb) -> assignerId == null
                ? cb.conjunction()
                : cb.equal(root.get("assignedBy").get("id"), assignerId);
    }

    /**
     * With an assignee: drops subtasks whose parent is also that person's task, because the app shows
     * those inside the parent's card. Everything else stays, including a group-task member's own
     * subtask (its group parent has no assignee), so counts match the rows of the "My tasks" list.
     */
    public static Specification<Task> excludeNestedSubtasks(Boolean enabled, UUID assigneeId) {
        return (root, query, cb) -> {
            if (!Boolean.TRUE.equals(enabled) || assigneeId == null || query == null) {
                return cb.conjunction();
            }
            Subquery<UUID> ownParent = query.subquery(UUID.class);
            Root<Task> parent = ownParent.from(Task.class);

            Subquery<UUID> collaboration = query.subquery(UUID.class);
            Root<TaskAssignment> assignment = collaboration.from(TaskAssignment.class);
            collaboration.select(assignment.get("id"))
                    .where(cb.equal(assignment.get("task"), parent),
                            cb.equal(assignment.get("user").get("id"), assigneeId));

            ownParent.select(parent.get("id"))
                    .where(cb.equal(parent, root.get("parentTask")),
                            cb.or(cb.equal(parent.join("assignee", JoinType.LEFT).get("id"), assigneeId),
                                    cb.exists(collaboration)));
            return cb.not(cb.exists(ownParent));
        };
    }

    public static Specification<Task> topLevelOnly(Boolean enabled) {
        return (root, query, cb) -> Boolean.TRUE.equals(enabled)
                ? cb.isNull(root.get("parentTask"))
                : cb.conjunction();
    }

    /**
     * Past its due date and not finished. {@code today} is the business-timezone date
     * ({@link com.ratana.task_management_api.common.time.BusinessClock#today()}), not the server's.
     */
    public static Specification<Task> overdue(Boolean enabled, LocalDate today) {
        return (root, query, cb) -> {
            if (!Boolean.TRUE.equals(enabled)) {
                return cb.conjunction();
            }
            return cb.and(
                    cb.isNotNull(root.get("dueDate")),
                    cb.lessThan(root.get("dueDate"), today),
                    cb.not(root.get("status").in(TaskStatus.FINISHED)));
        };
    }

    /**
     * Due within [from, to], both ends inclusive; either end may be null (open-ended). Any bound leaves
     * out tasks without a due date. A range that ends before it starts matches nothing.
     */
    public static Specification<Task> dueBetween(LocalDate from, LocalDate to) {
        return (root, query, cb) -> {
            if (from == null && to == null) {
                return cb.conjunction();
            }
            if (from != null && to != null && to.isBefore(from)) {
                return cb.disjunction();
            }
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isNotNull(root.get("dueDate")));
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("dueDate"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("dueDate"), to));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * Combines every optional filter field on {@link TaskFilterRequest} with AND. {@code today} is the
     * business-timezone date the overdue filter compares due dates with.
     */
    public static Specification<Task> fromFilter(TaskFilterRequest filter, LocalDate today) {
        return withStatus(filter.getTaskStatus())
                .and(withPriority(filter.getPriority()))
                .and(withDepartment(filter.getDepartmentId()))
                .and(withAssigneePosition(filter.getPositionId()))
                .and(withAssignee(filter.getAssigneeId()))
                .and(withCreator(filter.getCreatedById()))
                .and(withAssignedBy(filter.getAssignedById()))
                .and(topLevelOnly(filter.getTopLevelOnly()))
                .and(excludeNestedSubtasks(filter.getExcludeNestedSubtasks(), filter.getAssigneeId()))
                .and(overdue(filter.getOverdue(), today))
                .and(dueBetween(filter.getDueFrom(), filter.getDueTo()))
                .and(withKeyword(filter.getTitleContains()));
    }
}
