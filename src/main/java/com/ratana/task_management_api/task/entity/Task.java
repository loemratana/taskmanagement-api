package com.ratana.task_management_api.task.entity;

import com.ratana.task_management_api.file.entity.Attachment;
import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.user.entity.User;


import com.ratana.task_management_api.task.enums.Priority;
import com.ratana.task_management_api.task.enums.TaskStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "tasks")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Task {

    @Id
    @GeneratedValue(generator = "uuid2")
    @Column(columnDefinition = "UUID")
    private UUID id;

    @Version
    @Builder.Default
    private Long version = 0L;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    @Builder.Default
    private TaskStatus status = TaskStatus.TODO;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    @Builder.Default
    private Priority priority = Priority.MEDIUM;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id")
    private User creator;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_task_id")
    private Task parentTask;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by_id")
    private User assignedBy;

    /**
     * Someone the creator named to review submitted work besides themselves; null when only the
     * creator reviews. Work is always reported to the creator, never to a department manager.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    private User reviewer;


    // multiple employees
    @OneToMany(
            mappedBy="task",
            cascade=CascadeType.ALL,
            orphanRemoval=true
    )
    @Builder.Default
    private List<TaskAssignment> assignments =
            new ArrayList<>();

    // Task lists read every row's subtasks to compute progress; batching turns N lazy loads into a few IN queries.
    @OneToMany(mappedBy = "parentTask", cascade = CascadeType.ALL)
    @BatchSize(size = 50)
    @Builder.Default
    private List<Task> subtasks = new ArrayList<>();

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "start_date")
    private LocalDate startDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;


    @Column(name = "estimated_hours", precision = 6, scale = 2)
    private BigDecimal estimatedHours;

    @Column(name = "actual_hours", precision = 6, scale = 2)
    private BigDecimal actualHours;


    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")

    private Set<String> tags; // or List<String>

    @Column(name = "is_active")
    @Builder.Default
    private boolean active = true;

    /**
     * A task given to several people: it has no assignee, each person works on their own member
     * subtask, and its status is derived from theirs by TaskGroupService (never set by hand).
     */
    @Column(name = "is_group_task", nullable = false)
    @Builder.Default
    private boolean groupTask = false;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    /** When the task last became DONE/APPROVED; null while not completed. Maintained by {@link #setStatus}. */
    @Column(name = "completed_at")
    private Instant completedAt;

    /**
     * The department-group message that announced this task's (latest) assignment, so the
     * submission can be posted as a reply to it. Read-only for JPA: written only by
     * TaskRepository#saveTelegramMessage, so saving a task loaded earlier can't wipe them
     * and recording them never bumps @Version.
     */
    @Column(name = "telegram_chat_id", insertable = false, updatable = false)
    private String telegramChatId;

    @Column(name = "telegram_message_id", insertable = false, updatable = false)
    private Long telegramMessageId;

    @OneToMany(
            mappedBy="task",
            cascade=CascadeType.ALL,
            orphanRemoval=true
    )
    @Builder.Default
    private List<Attachment> attachments =
            new ArrayList<>();

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default

    private List<TaskComment> comments = new ArrayList<>();

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<TaskLog> logs = new ArrayList<>();

    // No inverse mapping to TaskReminderSetting on purpose: Hibernate can't lazy-load the non-owning
    // side of a @OneToOne, so it ran one extra SELECT for every task loaded (lists, dashboard, jobs).
    // Load a task's setting through TaskReminderSettingRepository instead.

    /**
     * Every status change goes through here, so completedAt can't drift: stamped on entering
     * DONE/APPROVED (APPROVED → DONE keeps the original time), cleared when the task is reopened.
     */
    public void setStatus(TaskStatus status) {
        boolean wasCompleted = isCompletedStatus(this.status);
        boolean nowCompleted = isCompletedStatus(status);
        if (nowCompleted && !wasCompleted) {
            completedAt = Instant.now();
        } else if (!nowCompleted) {
            completedAt = null;
        }
        this.status = status;
    }

    /** Builder-created tasks bypass setStatus; cover a task created already completed. */
    @PrePersist
    void stampCompletedAtOnCreate() {
        if (isCompletedStatus(status) && completedAt == null) {
            completedAt = Instant.now();
        }
    }

    private static boolean isCompletedStatus(TaskStatus status) {
        return status != null && status.isCompleted();
    }

    /**
     * Past its due date and not finished; the same rule as {@code TaskSpecifications.overdue}.
     * {@code today} is the business-timezone date ({@code BusinessClock.today()}).
     */
    public boolean isOverdueOn(LocalDate today) {
        return dueDate != null && dueDate.isBefore(today) && !TaskStatus.FINISHED.contains(status);
    }

    /** True if user is the primary assignee or listed in multi-assignee assignments. */
    public boolean isAssignee(UUID userId) {
        if (userId == null) {
            return false;
        }
        if (assignee != null && userId.equals(assignee.getId())) {
            return true;
        }
        return assignments != null && assignments.stream()
                .anyMatch(a -> a.getUser() != null && userId.equals(a.getUser().getId()));
    }


    /**
     * The people the task's work is reported to: they review submissions and get the updates. Its
     * creator and the reviewer the creator named, while their accounts are active. When neither is
     * (the creator left and named no one), the manager of the task's department takes over, so the
     * work never waits for someone who can't answer. Empty only when that department has no active
     * manager either.
     *
     * <p>Not the assignee's own manager. Call inside a transaction: it follows lazy user links.
     */
    public List<User> reportsTo() {
        List<User> people = new ArrayList<>(2);
        if (creator != null && creator.isAccountEnabled()) {
            people.add(creator);
        }
        if (reviewer != null && reviewer.isAccountEnabled()
                && (creator == null || !reviewer.getId().equals(creator.getId()))) {
            people.add(reviewer);
        }
        if (people.isEmpty() && department != null && department.isActive()
                && department.getManager() != null && department.getManager().isAccountEnabled()) {
            people.add(department.getManager());
        }
        return people;
    }

    /** True when {@code userId} is one of {@link #reportsTo()}: they may review, close and see the task. */
    public boolean isReportedTo(UUID userId) {
        return userId != null && reportsTo().stream().anyMatch(person -> userId.equals(person.getId()));
    }

    /**
     * True when the work is reported to {@code userId} and nobody else: their own task with no active
     * reviewer, or the department manager's own work once they stand in for a creator who left. No
     * one else could decide on it, so their submission completes it. False when nobody can review.
     */
    public boolean isReportedOnlyTo(UUID userId) {
        List<User> people = reportsTo();
        return userId != null && !people.isEmpty() && people.stream().allMatch(person -> userId.equals(person.getId()));
    }

    public void addAssignment(TaskAssignment assignment) {
        assignments.add(assignment);
        assignment.setTask(this);
    }

    /**
     * 0–100, derived from status. Approved/done tasks are 100 and cancelled ones 0; otherwise a task
     * with active, non-cancelled subtasks shows the average of their status weights, and a task without
     * them shows its own status weight. Must run inside a transaction — it reads the lazy {@code subtasks}.
     */
    public int computeProgress() {
        if (status == null) {
            return 0;
        }
        if (isCompletedStatus(status) || status == TaskStatus.CANCELLED) {
            return status.progressWeight();
        }

        List<Task> countable = countableSubtasks();
        if (countable.isEmpty()) {
            return status.progressWeight();
        }
        double average = countable.stream()
                .mapToInt(subtask -> subtask.getStatus().progressWeight())
                .average()
                .orElse(0);
        return (int) Math.round(average);
    }

    /**
     * Subtasks that count toward progress (and, for a group task, toward its status): active and
     * not cancelled. Must run inside a transaction — it reads the lazy {@code subtasks}.
     */
    public List<Task> countableSubtasks() {
        return subtasks == null
                ? List.of()
                : subtasks.stream()
                        .filter(Task::isActive)
                        .filter(subtask -> subtask.getStatus() != null
                                && subtask.getStatus() != TaskStatus.CANCELLED)
                        .toList();
    }


}
