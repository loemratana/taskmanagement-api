package com.ratana.task_management_api.task.service;

import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.task.enums.ViewScope;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;

/**
 * Single gate for resource-scoped task authorization.
 * Controllers may use coarse {@code @PreAuthorize}; this service owns dept/team/assignee rules.
 *
 * <p>"Team" scope (managers): tasks the actor created or is assigned to, plus tasks whose
 * primary assignee reports directly to the actor (User.manager). Reviewing is limited to
 * direct reports' tasks, so a manager never approves their own work.
 */
public interface TaskAuthorizationService {

    boolean canCreateTask(UserPrincipal actor);

    void assertCanCreate(UserPrincipal actor);

    /** targetUser is the employee being considered for assignment. */
    boolean canAssignTask(UserPrincipal actor, Task task, User targetUser);

    void assertCanAssign(UserPrincipal actor, Task task, User targetUser);

    boolean canViewTask(UserPrincipal actor, Task task);

    void assertCanView(UserPrincipal actor, Task task);

    boolean canUpdateTask(UserPrincipal actor, Task task);

    void assertCanUpdate(UserPrincipal actor, Task task);

    boolean canTransition(UserPrincipal actor, Task task, TaskStatus target);

    boolean canReview(UserPrincipal actor, Task task);

    /** Reviewer may review tasks in every department (same rule as the all-scope branch of canReview). */
    boolean canReviewAll(UserPrincipal actor);

    /** Reviewer may review tasks in their own department only. */
    boolean canReviewDepartment(UserPrincipal actor);

    /** Reviewer may review their direct reports' tasks only. */
    boolean canReviewTeam(UserPrincipal actor);

    /** Archiving (soft delete) needs tasks:delete and is limited to tasks the actor can see. */
    boolean canArchive(UserPrincipal actor, Task task);

    void assertCanArchive(UserPrincipal actor, Task task);

    boolean canClose(UserPrincipal actor, Task task);

    boolean canCancel(UserPrincipal actor, Task task);

    /**
     * Title, priority and due date are set by whoever manages the task. An assignee whose only
     * update right is tasks:update:own may change the description only (Q-09).
     */
    boolean canEditPlanningFields(UserPrincipal actor, Task task);

    ViewScope resolveViewScope(UserPrincipal actor);

    boolean isAssignee(UserPrincipal actor, Task task);
}
