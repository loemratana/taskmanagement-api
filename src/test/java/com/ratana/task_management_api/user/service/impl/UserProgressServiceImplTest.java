package com.ratana.task_management_api.user.service.impl;

import com.ratana.task_management_api.common.time.BusinessClock;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.entity.TaskSubmission;
import com.ratana.task_management_api.task.enums.Priority;
import com.ratana.task_management_api.task.enums.SubmissionStatus;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.task.repository.TaskRepository;
import com.ratana.task_management_api.task.repository.TaskSubmissionRepository;
import com.ratana.task_management_api.user.dto.response.UserProgressResponse;
import com.ratana.task_management_api.user.entity.User;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserProgressServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Phnom_Penh");
    /** Wednesday; the week runs Mon 7 – Sun 13 Dec 2026, last week Mon 30 Nov – Sun 6 Dec. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);
    private static final UUID USER_ID = UUID.randomUUID();

    @Mock private TaskRepository taskRepository;
    @Mock private TaskSubmissionRepository submissionRepository;

    private UserProgressServiceImpl service;
    private final User user = new User();

    @BeforeEach
    void setUp() {
        BusinessClock clock = BusinessClock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);
        service = new UserProgressServiceImpl(taskRepository, submissionRepository, clock);
        user.setId(USER_ID);
    }

    private static Instant at(LocalDate date) {
        return date.atTime(12, 0).atZone(ZONE).toInstant();
    }

    private static Task task(String title, TaskStatus status, LocalDate due) {
        return Task.builder().id(UUID.nameUUIDFromBytes(title.getBytes())).title(title).status(status)
                .priority(Priority.MEDIUM).dueDate(due).build();
    }

    private TaskSubmission submitted(Task task, int round, LocalDate on, SubmissionStatus status, LocalDate reviewed) {
        return TaskSubmission.builder().id(UUID.nameUUIDFromBytes((task.getTitle() + round).getBytes())).task(task)
                .submittedBy(user).round(round).status(status).submittedAt(at(on))
                .reviewedAt(reviewed == null ? null : at(reviewed)).build();
    }

    @Test
    @DisplayName("Streak: on-time deliveries in a row, reset by a late one; best is the longest run")
    void streak() {
        Task a = task("a", TaskStatus.DONE, LocalDate.of(2026, 11, 20));
        Task b = task("b", TaskStatus.DONE, LocalDate.of(2026, 11, 25));
        Task late = task("late", TaskStatus.DONE, LocalDate.of(2026, 11, 26));
        Task c = task("c", TaskStatus.IN_REVIEW, LocalDate.of(2026, 12, 10));
        Task d = task("d", TaskStatus.APPROVED, null);
        when(taskRepository.findActiveByParticipant(USER_ID)).thenReturn(List.of(a, b, late, c, d));
        when(submissionRepository.findAllBySubmittedById(USER_ID)).thenReturn(List.of(
                submitted(a, 1, LocalDate.of(2026, 11, 18), SubmissionStatus.APPROVED, LocalDate.of(2026, 11, 19)),
                submitted(b, 1, LocalDate.of(2026, 11, 24), SubmissionStatus.APPROVED, LocalDate.of(2026, 11, 24)),
                submitted(late, 1, LocalDate.of(2026, 11, 28), SubmissionStatus.APPROVED, LocalDate.of(2026, 11, 29)),
                submitted(c, 1, LocalDate.of(2026, 12, 8), SubmissionStatus.PENDING, null),
                submitted(d, 1, LocalDate.of(2026, 12, 9), SubmissionStatus.APPROVED, LocalDate.of(2026, 12, 9))));

        UserProgressResponse.Streak streak = service.getProgress(USER_ID).streak();

        assertThat(streak.current()).isEqualTo(2);
        assertThat(streak.best()).isEqualTo(2);
        assertThat(streak.lastDeliveredOn()).isEqualTo(LocalDate.of(2026, 12, 9));
    }

    @Test
    @DisplayName("Week recap: deliveries by first submission day, approvals and rejections by review day")
    void weeks() {
        Task reworked = task("reworked", TaskStatus.IN_PROGRESS, LocalDate.of(2026, 12, 8));
        Task lastWeek = task("lastWeek", TaskStatus.DONE, LocalDate.of(2026, 12, 1));
        Task closedWithoutSubmission = task("closed", TaskStatus.DONE, LocalDate.of(2026, 12, 7));
        closedWithoutSubmission.setCompletedAt(at(LocalDate.of(2026, 12, 7)));
        Task notDelivered = task("open", TaskStatus.TODO, LocalDate.of(2026, 12, 8));
        when(taskRepository.findActiveByParticipant(USER_ID))
                .thenReturn(List.of(reworked, lastWeek, closedWithoutSubmission, notDelivered));
        when(submissionRepository.findAllBySubmittedById(USER_ID)).thenReturn(List.of(
                // First delivered Tuesday on time, sent back Wednesday, resubmitted Wednesday: one delivery.
                submitted(reworked, 1, LocalDate.of(2026, 12, 8), SubmissionStatus.REJECTED, LocalDate.of(2026, 12, 9)),
                submitted(reworked, 2, LocalDate.of(2026, 12, 9), SubmissionStatus.PENDING, null),
                submitted(lastWeek, 1, LocalDate.of(2026, 12, 2), SubmissionStatus.APPROVED, LocalDate.of(2026, 12, 3))));

        UserProgressResponse progress = service.getProgress(USER_ID);

        UserProgressResponse.WeekRecap thisWeek = progress.thisWeek();
        assertThat(thisWeek.from()).isEqualTo(LocalDate.of(2026, 12, 7));
        assertThat(thisWeek.to()).isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(thisWeek.delivered()).isEqualTo(2);
        assertThat(thisWeek.onTime()).isEqualTo(2);
        assertThat(thisWeek.late()).isZero();
        assertThat(thisWeek.approved()).isZero();
        assertThat(thisWeek.rejected()).isEqualTo(1);
        assertThat(thisWeek.deliveredPerDay()).containsExactly(1, 1, 0, 0, 0, 0, 0);

        UserProgressResponse.WeekRecap previous = progress.lastWeek();
        assertThat(previous.from()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(previous.delivered()).isEqualTo(1);
        assertThat(previous.approved()).isEqualTo(1);
        assertThat(previous.late()).isEqualTo(1);
    }

    @Test
    @DisplayName("Nothing delivered yet: zero streak and empty weeks")
    void empty() {
        when(taskRepository.findActiveByParticipant(USER_ID)).thenReturn(List.of());
        when(submissionRepository.findAllBySubmittedById(USER_ID)).thenReturn(List.of());

        UserProgressResponse progress = service.getProgress(USER_ID);

        assertThat(progress.streak().current()).isZero();
        assertThat(progress.streak().best()).isZero();
        assertThat(progress.streak().lastDeliveredOn()).isNull();
        assertThat(progress.thisWeek().deliveredPerDay()).containsExactly(0, 0, 0, 0, 0, 0, 0);
    }
}
