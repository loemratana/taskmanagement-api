package com.ratana.task_management_api.task.service.impl;

import com.ratana.task_management_api.common.time.BusinessClock;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.task.dto.response.ManagerAssignedKpiResponse;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.enums.Priority;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.task.repository.TaskRepository;
import com.ratana.task_management_api.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;
import com.ratana.task_management_api.report.dto.ReportFilter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskKpiServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Phnom_Penh");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);

    @Mock private TaskRepository taskRepository;

    private TaskKpiServiceImpl service;
    private final UserPrincipal manager = mock(UserPrincipal.class);
    private final User dara = new User();

    @BeforeEach
    void setUp() {
        BusinessClock clock = BusinessClock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);
        service = new TaskKpiServiceImpl(taskRepository, clock);
        dara.setId(UUID.nameUUIDFromBytes("dara".getBytes()));
        dara.setFullName("Dara");
    }

    private static Instant at(LocalDate date) {
        return date.atTime(12, 0).atZone(ZONE).toInstant();
    }

    private Task task(String title, TaskStatus status, LocalDate due, LocalDate completed) {
        return Task.builder().id(UUID.nameUUIDFromBytes(title.getBytes())).title(title).status(status)
                .priority(Priority.MEDIUM).assignee(dara).dueDate(due)
                .completedAt(completed == null ? null : at(completed)).build();
    }

    @SuppressWarnings("unchecked")
    private static Specification<Task> anyTaskSpec() {
        return any(Specification.class);
    }

    private void givenTasks(Task... tasks) {
        UUID managerId = UUID.nameUUIDFromBytes("manager".getBytes());
        when(manager.getId()).thenReturn(managerId);
        when(taskRepository.findAll(anyTaskSpec())).thenReturn(List.of(tasks));
    }

    @Test
    @DisplayName("No range: every assigned task counts and the chart covers the last 7 days")
    void noRange_countsEverything() {
        givenTasks(
                task("early", TaskStatus.DONE, LocalDate.of(2026, 10, 1), TODAY.minusDays(1)),
                task("open", TaskStatus.TODO, LocalDate.of(2026, 12, 20), null),
                task("undated", TaskStatus.IN_PROGRESS, null, null));

        ManagerAssignedKpiResponse kpi = service.assignedKpi(manager, null, null, null);

        assertThat(kpi.totalTasks()).isEqualTo(3);
        assertThat(kpi.doneTasks()).isEqualTo(1);
        assertThat(kpi.weeklyCompletions()).hasSize(7);
        assertThat(kpi.weeklyCompletions().getLast().date()).isEqualTo(TODAY);
    }

    @Test
    @DisplayName("Range: every number follows the tasks the query returns (due-date filtering is in SQL)")
    void range_countsReturnedTasks() {
        givenTasks(
                task("in-done", TaskStatus.DONE, LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 2)),
                task("in-overdue", TaskStatus.TODO, LocalDate.of(2026, 12, 5), null));

        ManagerAssignedKpiResponse kpi = service.assignedKpi(manager, new ReportFilter(),
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        assertThat(kpi.totalTasks()).isEqualTo(2);
        assertThat(kpi.doneTasks()).isEqualTo(1);
        assertThat(kpi.overdueTasks()).isEqualTo(1);
        assertThat(kpi.topPerformers()).singleElement()
                .satisfies(member -> assertThat(member.totalTasks()).isEqualTo(2));
        assertThat(kpi.memberWorkload()).singleElement()
                .satisfies(member -> assertThat(member.taskCount()).isEqualTo(1));
    }

    @Test
    @DisplayName("Range chart runs from the start to today when the range ends in the future")
    void rangeChart_stopsAtToday() {
        List<LocalDate> days = TaskKpiServiceImpl.chartDays(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), TODAY);

        assertThat(days).hasSize(9);
        assertThat(days.getFirst()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(days.getLast()).isEqualTo(TODAY);
    }

    @Test
    @DisplayName("A long range shows only its last 31 days")
    void rangeChart_isCapped() {
        List<LocalDate> days = TaskKpiServiceImpl.chartDays(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30), TODAY);

        assertThat(days).hasSize(31);
        assertThat(days.getLast()).isEqualTo(LocalDate.of(2026, 6, 30));
    }

    @Test
    @DisplayName("A range wholly in the future, or inverted, has no chart days")
    void rangeChart_emptyWhenNothingToShow() {
        assertThat(TaskKpiServiceImpl.chartDays(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31), TODAY)).isEmpty();
        assertThat(TaskKpiServiceImpl.chartDays(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 1), TODAY)).isEmpty();
    }
}
