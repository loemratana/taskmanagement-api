package com.ratana.task_management_api.user.service.impl;

import com.ratana.task_management_api.performance.config.PerformanceProperties;
import com.ratana.task_management_api.performance.service.PerformanceFactsLoader;
import com.ratana.task_management_api.performance.service.PerformanceScoreCalculator;
import com.ratana.task_management_api.performance.service.PerformanceScoreCalculatorTest;
import com.ratana.task_management_api.user.service.UserPerformanceService;
import com.ratana.task_management_api.common.exception.BadRequestException;
import com.ratana.task_management_api.common.time.BusinessClock;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.entity.TaskSubmission;
import com.ratana.task_management_api.task.enums.Priority;
import com.ratana.task_management_api.task.enums.SubmissionStatus;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.task.repository.TaskRepository;
import com.ratana.task_management_api.task.repository.TaskSubmissionRepository;
import com.ratana.task_management_api.user.dto.response.UserPerformanceResponse;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserPerformanceServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Phnom_Penh");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    @Mock private UserRepository userRepository;
    @Mock private TaskRepository taskRepository;
    @Mock private TaskSubmissionRepository taskSubmissionRepository;

    private UserPerformanceService service;
    private final User user = new User();

    @BeforeEach
    void setUp() {
        BusinessClock clock = BusinessClock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);
        PerformanceProperties properties = PerformanceScoreCalculatorTest.defaults(0);
        PerformanceScoreCalculator calculator = new PerformanceScoreCalculator(properties);
        PerformanceFactsLoader factsLoader =
                new PerformanceFactsLoader(taskRepository, taskSubmissionRepository, calculator, properties);
        service = new UserPerformanceServiceImpl(userRepository, taskRepository, taskSubmissionRepository,
                factsLoader, calculator, clock);
        user.setId(UUID.nameUUIDFromBytes("dara".getBytes()));
        user.setFullName("Dara");
    }

    private static Instant at(LocalDate date) {
        return date.atTime(12, 0).atZone(ZONE).toInstant();
    }

    private static Task task(String title, TaskStatus status, Priority priority, LocalDate created, LocalDate due,
                             LocalDate completed) {
        return Task.builder().id(UUID.nameUUIDFromBytes(title.getBytes())).title(title).status(status).priority(priority)
                .createdAt(at(created)).dueDate(due).completedAt(completed == null ? null : at(completed)).build();
    }

    private TaskSubmission submission(Task task, int round, SubmissionStatus status, LocalDate reviewed) {
        return TaskSubmission.builder().id(UUID.nameUUIDFromBytes((task.getTitle() + round).getBytes())).task(task).submittedBy(user).round(round).status(status)
                .submittedAt(at(task.getDueDate() != null ? task.getDueDate() : TODAY))
                .reviewedAt(reviewed == null ? null : at(reviewed)).build();
    }

    @Test
    @DisplayName("Counts, rates, score and task lists over the user's tasks and submissions")
    void performance_summary() {
        LocalDate created = TODAY.minusDays(30);
        Task onTime = task("On time", TaskStatus.DONE, Priority.HIGH, created, TODAY.minusDays(10), TODAY.minusDays(12));
        Task late = task("Late", TaskStatus.APPROVED, Priority.MEDIUM, created, TODAY.minusDays(10), TODAY.minusDays(5));
        Task overdue = task("Overdue", TaskStatus.IN_PROGRESS, Priority.HIGH, created, TODAY.minusDays(1), null);
        Task upcoming = task("Upcoming", TaskStatus.TODO, Priority.LOW, created, TODAY.plusDays(3), null);
        Task cancelled = task("Cancelled", TaskStatus.CANCELLED, Priority.LOW, created, TODAY.minusDays(3), null);
        Task blocked = task("Blocked", TaskStatus.BLOCKED, Priority.MEDIUM, created, null, null);
        Task inReview = task("In review", TaskStatus.IN_REVIEW, Priority.MEDIUM, created, TODAY.plusDays(10), null);
        Task tooOld = task("Before range", TaskStatus.DONE, Priority.HIGH, TODAY.minusDays(90), null, TODAY.minusDays(80));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(taskRepository.findActiveByParticipant(user.getId()))
                .thenReturn(List.of(onTime, late, overdue, upcoming, cancelled, blocked, inReview, tooOld));
        when(taskSubmissionRepository.findAllBySubmittedById(user.getId())).thenReturn(List.of(
                submission(onTime, 1, SubmissionStatus.APPROVED, TODAY.minusDays(12)),
                submission(late, 1, SubmissionStatus.REJECTED, TODAY.minusDays(8)),
                submission(late, 2, SubmissionStatus.APPROVED, TODAY.minusDays(5)),
                submission(inReview, 1, SubmissionStatus.PENDING, null),
                submission(tooOld, 1, SubmissionStatus.APPROVED, TODAY.minusDays(80))));

        UserPerformanceResponse response = service.getPerformance(user.getId(), TODAY.minusDays(60), TODAY);

        UserPerformanceResponse.TaskSummary tasks = response.tasks();
        assertThat(tasks.total()).isEqualTo(7);
        assertThat(tasks.active()).isEqualTo(4);
        assertThat(tasks.completed()).isEqualTo(2);
        assertThat(tasks.cancelled()).isEqualTo(1);
        assertThat(tasks.overdue()).isEqualTo(1);
        assertThat(tasks.completedOnTime()).isEqualTo(1);
        assertThat(tasks.completedLate()).isEqualTo(1);

        assertThat(response.rates().completionRate()).isEqualTo(33.3);
        assertThat(response.rates().onTimeRate()).isEqualTo(50.0);
        assertThat(response.rates().overdueRate()).isEqualTo(25.0);
        assertThat(response.submissions().total()).isEqualTo(4);
        // first pass is per task with a submission: approved in round 1 on 1 of 3
        assertThat(response.submissions().firstPassApprovalRate()).isEqualTo(33.3);

        assertThat(response.upcomingDeadlines()).extracting(UserPerformanceResponse.TaskBrief::title)
                .containsExactly("Upcoming");
        assertThat(response.overdueTasks()).extracting(UserPerformanceResponse.TaskBrief::title)
                .containsExactly("Overdue");
    }

    @Test
    @DisplayName("No tasks: score 0, nothing divided by zero")
    void performance_noTasks() {
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(taskRepository.findActiveByParticipant(user.getId())).thenReturn(List.of());
        when(taskSubmissionRepository.findAllBySubmittedById(user.getId())).thenReturn(List.of());

        UserPerformanceResponse response = service.getPerformance(user.getId(), null, null);

        assertThat(response.tasks().total()).isZero();
        assertThat(response.performanceScore()).isZero();
        assertThat(response.stars()).isNull();
        assertThat(response.rating()).isEqualTo("NO_DATA");
    }

    @Test
    @DisplayName("Score, stars and rating are the leaderboard's: same tasks, same formula")
    void performance_scoreMatchesLeaderboard() {
        LocalDate due = TODAY.minusDays(5);
        List<Task> delivered = List.of(
                assignedToUser(task("A", TaskStatus.DONE, Priority.MEDIUM, TODAY.minusDays(19), due, due)),
                assignedToUser(task("B", TaskStatus.DONE, Priority.MEDIUM, TODAY.minusDays(19), due, due)),
                assignedToUser(task("C", TaskStatus.DONE, Priority.MEDIUM, TODAY.minusDays(19), due, due)));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(taskRepository.findActiveByParticipant(user.getId())).thenReturn(delivered);
        when(taskRepository.findActiveForPerformance(Set.of(user.getId()))).thenReturn(delivered);

        UserPerformanceResponse response = service.getPerformance(user.getId(), TODAY.minusDays(30), TODAY);

        // Delivered on the due date: speed 50, everything else 100, so raw 95; adjusted (3 * 95 + 5 * 70) / 8.
        assertThat(response.performanceScore()).isEqualTo(79.4);
        assertThat(response.stars()).isEqualTo(4.0);
        assertThat(response.rating()).isEqualTo("GOOD");
    }

    private Task assignedToUser(Task task) {
        task.setAssignee(user);
        return task;
    }

    @Test
    @DisplayName("from after to is rejected")
    void performance_badRange() {
        assertThatThrownBy(() -> service.getPerformance(user.getId(), TODAY, TODAY.minusDays(1)))
                .isInstanceOf(BadRequestException.class);
    }
}
