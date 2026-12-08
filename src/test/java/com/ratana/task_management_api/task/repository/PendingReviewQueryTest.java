package com.ratana.task_management_api.task.repository;

import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.entity.TaskSubmission;
import com.ratana.task_management_api.task.enums.Priority;
import com.ratana.task_management_api.task.enums.SubmissionStatus;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.enums.UserStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the review queue query against the real database. Rows are created inside the test's
 * transaction, which rolls back, so nothing is left behind.
 *
 * <p>The queue re-states {@link Task#reportsTo()} in JPQL. These tests hold the two together: for
 * every person, the query must return exactly the pending submissions whose task
 * {@link Task#isReportedTo reports to} them, minus their own.
 */
@SpringBootTest
@Transactional
class PendingReviewQueryTest {

    @Autowired
    private TaskSubmissionRepository submissionRepository;

    @Autowired
    private EntityManager entityManager;

    private final List<User> people = new ArrayList<>();
    private final List<TaskSubmission> pending = new ArrayList<>();

    private User creator;
    private User reviewer;
    private User departmentManager;
    private User assignee;
    private User outsider;
    private Department department;

    @BeforeEach
    void setUp() {
        creator = person("creator");
        reviewer = person("reviewer");
        departmentManager = person("dept-manager");
        assignee = person("assignee");
        outsider = person("outsider");
        department = Department.builder().name("Query test " + UUID.randomUUID()).manager(departmentManager).build();
        entityManager.persist(department);
    }

    @Test
    @DisplayName("Creator, named reviewer and the department-manager fallback all match Task#isReportedTo")
    void queueMatchesReportsTo() {
        submitted(task(creator, null));                    // only the creator reviews
        submitted(task(creator, reviewer));                // the creator and the reviewer
        User departed = person("departed");
        departed.setActive(false);
        submitted(task(departed, null));                   // creator left: the department manager
        User suspended = person("suspended");
        suspended.setStatus(UserStatus.SUSPENDED);
        User leftReviewer = person("left-reviewer");
        leftReviewer.setStatus(UserStatus.INACTIVE);
        submitted(task(suspended, leftReviewer));          // both left: the department manager
        submitted(task(departed, reviewer));               // creator left, reviewer active: only the reviewer
        entityManager.flush();
        entityManager.clear();

        assertQueueMatchesRule();

        // Spot checks, so a bug shared by the query and the rule still shows.
        assertThat(queueOf(creator)).hasSize(2);
        assertThat(queueOf(reviewer)).hasSize(2);
        assertThat(queueOf(departmentManager)).hasSize(2);
        assertThat(queueOf(outsider)).isEmpty();
        assertThat(queueOf(assignee)).isEmpty();   // never their own submission
    }

    @Test
    @DisplayName("An inactive department leaves an orphaned task to nobody")
    void inactiveDepartment_noFallback() {
        department.setActive(false);
        User departed = person("departed");
        departed.setActive(false);
        submitted(task(departed, null));
        entityManager.flush();
        entityManager.clear();

        assertQueueMatchesRule();
        assertThat(queueOf(departmentManager)).isEmpty();
    }

    /** For everyone involved, the query's rows are exactly what the Java rule says. */
    private void assertQueueMatchesRule() {
        for (User user : people) {
            Set<UUID> expected = pending.stream()
                    .map(submission -> entityManager.find(TaskSubmission.class, submission.getId()))
                    .filter(submission -> !submission.getSubmittedBy().getId().equals(user.getId()))
                    .filter(submission -> submission.getTask().isReportedTo(user.getId()))
                    .map(TaskSubmission::getId)
                    .collect(Collectors.toSet());
            assertThat(queueOf(user)).as("review queue of %s", user.getFullName())
                    .containsExactlyInAnyOrderElementsOf(expected);
        }
    }

    private Set<UUID> queueOf(User user) {
        return submissionRepository
                .findPendingReportedTo(SubmissionStatus.PENDING, user.getId(), UserStatus.ACTIVE, Pageable.unpaged())
                .stream()
                .map(TaskSubmission::getId)
                .filter(id -> pending.stream().anyMatch(submission -> submission.getId().equals(id)))
                .collect(Collectors.toSet());
    }

    private User person(String name) {
        User user = new User();
        user.setEmail(name + "-" + UUID.randomUUID() + "@query-test.local");
        user.setFullName("Query test " + name);
        user.setPasswordHash("x");
        entityManager.persist(user);
        people.add(user);
        return user;
    }

    private Task task(User taskCreator, User taskReviewer) {
        Task task = Task.builder().title("Query test task").status(TaskStatus.IN_REVIEW).priority(Priority.MEDIUM)
                .creator(taskCreator).reviewer(taskReviewer).assignee(assignee).department(department).build();
        entityManager.persist(task);
        return task;
    }

    private void submitted(Task task) {
        TaskSubmission submission = TaskSubmission.builder().task(task).submittedBy(assignee).round(1).note("done")
                .build();
        entityManager.persist(submission);
        pending.add(submission);
    }
}
