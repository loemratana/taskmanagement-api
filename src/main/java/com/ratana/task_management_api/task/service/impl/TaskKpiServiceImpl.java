package com.ratana.task_management_api.task.service.impl;

import com.ratana.task_management_api.task.service.TaskKpiService;
import com.ratana.task_management_api.common.time.BusinessClock;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.task.dto.response.ManagerAssignedKpiResponse;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.task.repository.TaskRepository;
import com.ratana.task_management_api.task.specification.TaskSpecifications;
import com.ratana.task_management_api.report.dto.ReportFilter;
import com.ratana.task_management_api.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class TaskKpiServiceImpl implements TaskKpiService {

    private static final int TOP_PERFORMER_LIMIT = 10;

    /** Days in the completions chart with no date range. */
    private static final int DEFAULT_CHART_DAYS = 7;

    /** Longest completions chart for a date range; a longer range shows its last days. */
    private static final int MAX_CHART_DAYS = 31;

    private final TaskRepository taskRepository;

    /** Day boundaries for KPI stats (overdue, weekly completions) follow the business timezone. */
    private final BusinessClock businessClock;

    @Override
    @Transactional(readOnly = true)
    public ManagerAssignedKpiResponse assignedKpi(UserPrincipal actor, ReportFilter filter, LocalDate from, LocalDate to) {
        ReportFilter f = filter != null ? filter : new ReportFilter();
        // Only the caller's own assigned tasks, so department and position just narrow them: no scope check.
        List<Task> tasks = taskRepository.findAll(TaskSpecifications.withAssignedBy(actor.getId())
                .and(TaskSpecifications.activeOnly())
                .and(TaskSpecifications.countedInKpi())
                .and(TaskSpecifications.dueBetween(from, to))
                .and(TaskSpecifications.withDepartment(f.getDepartmentId()))
                .and(TaskSpecifications.withAssigneePosition(f.getPositionId()))
                .and(TaskSpecifications.fetchAssigneeWithPosition()));
        LocalDate today = businessClock.today();

        long overdue = tasks.stream().filter(task -> task.isOverdueOn(today)).count();

        // Per-assignee stats; only the primary assignee is counted.
        Map<UUID, List<Task>> byAssignee = tasks.stream()
                .filter(task -> task.getAssignee() != null)
                .collect(Collectors.groupingBy(task -> task.getAssignee().getId(), LinkedHashMap::new, Collectors.toList()));

        List<ManagerAssignedKpiResponse.MemberWorkload> workload = byAssignee.values().stream()
                .map(memberTasks -> {
                    User member = memberTasks.getFirst().getAssignee();
                    return ManagerAssignedKpiResponse.MemberWorkload.builder()
                            .memberId(member.getId())
                            .memberName(member.getFullName())
                            .avatarUrl(member.getAvatarUrl())
                            .taskCount(memberTasks.stream().filter(task -> !task.getStatus().isFinished()).count())
                            .build();
                })
                .filter(member -> member.taskCount() > 0)
                .sorted(Comparator.comparingLong(ManagerAssignedKpiResponse.MemberWorkload::taskCount).reversed())
                .toList();

        List<ManagerAssignedKpiResponse.MemberPerformance> performers = byAssignee.values().stream()
                .map(memberTasks -> toPerformance(memberTasks, today))
                .sorted(Comparator.comparingDouble(ManagerAssignedKpiResponse.MemberPerformance::completionRate).reversed()
                        .thenComparing(Comparator.comparingLong(ManagerAssignedKpiResponse.MemberPerformance::totalTasks).reversed()))
                .limit(TOP_PERFORMER_LIMIT)
                .toList();

        Map<LocalDate, Long> completionsByDay = tasks.stream()
                .filter(task -> task.getStatus().isCompleted() && task.getCompletedAt() != null)
                .collect(Collectors.groupingBy(task -> completionDate(task), Collectors.counting()));
        List<ManagerAssignedKpiResponse.DailyCompletion> weekly = new ArrayList<>();
        for (LocalDate day : chartDays(from, to, today)) {
            weekly.add(new ManagerAssignedKpiResponse.DailyCompletion(day, completionsByDay.getOrDefault(day, 0L)));
        }

        log.debug("Assigned-task KPI for manager {}: {} task(s), {} assignee(s)", actor.getId(), tasks.size(), byAssignee.size());
        return ManagerAssignedKpiResponse.builder()
                .totalTasks(tasks.size())
                .pendingTasks(countStatus(tasks, TaskStatus.IN_PROGRESS))
                // BLOCKED reads as to-do in the app, so it's counted here rather than vanishing from the breakdown.
                .todoTasks(countStatus(tasks, TaskStatus.TODO) + countStatus(tasks, TaskStatus.BLOCKED))
                .reviewTasks(countStatus(tasks, TaskStatus.IN_REVIEW))
                .doneTasks(tasks.stream().filter(task -> task.getStatus().isCompleted()).count())
                .rejectedTasks(countStatus(tasks, TaskStatus.REJECTED))
                .overdueTasks(overdue)
                .memberWorkload(workload)
                .weeklyCompletions(weekly)
                .topPerformers(performers)
                .build();
    }

    private ManagerAssignedKpiResponse.MemberPerformance toPerformance(List<Task> memberTasks, LocalDate today) {
        User member = memberTasks.getFirst().getAssignee();
        List<Task> completed = memberTasks.stream().filter(task -> task.getStatus().isCompleted()).toList();
        long onTime = completed.stream()
                .filter(task -> task.getDueDate() == null
                        || task.getCompletedAt() == null
                        || !completionDate(task).isAfter(task.getDueDate()))
                .count();

        return ManagerAssignedKpiResponse.MemberPerformance.builder()
                .memberId(member.getId())
                .memberName(member.getFullName())
                .avatarUrl(member.getAvatarUrl())
                .positionName(member.getPosition() != null ? member.getPosition().getName() : null)
                .totalTasks(memberTasks.size())
                .completedTasks(completed.size())
                .overdueTasks(memberTasks.stream().filter(task -> task.isOverdueOn(today)).count())
                .completionRate(percent(completed.size(), memberTasks.size()))
                .onTimeRate(percent(onTime, completed.size()))
                .build();
    }

    /**
     * The days the completions chart covers. No range: the last 7 days. With a range: from its start
     * (or 30 days before its end) to its end, never past today, at most 31 days. An empty list when the
     * range lies wholly in the future or is inverted.
     */
    static List<LocalDate> chartDays(LocalDate from, LocalDate to, LocalDate today) {
        if (from == null && to == null) {
            return today.minusDays(DEFAULT_CHART_DAYS - 1L).datesUntil(today.plusDays(1)).toList();
        }
        LocalDate end = to == null || to.isAfter(today) ? today : to;
        LocalDate earliest = end.minusDays(MAX_CHART_DAYS - 1L);
        LocalDate start = from == null || from.isBefore(earliest) ? earliest : from;
        return start.isAfter(end) ? List.of() : start.datesUntil(end.plusDays(1)).toList();
    }

    private LocalDate completionDate(Task task) {
        return businessClock.dateOf(task.getCompletedAt());
    }

    private static long countStatus(List<Task> tasks, TaskStatus status) {
        return tasks.stream().filter(task -> task.getStatus() == status).count();
    }

    /** 0-100, one decimal place; 0 when there is nothing to divide by. */
    private static double percent(long part, long whole) {
        return whole == 0 ? 0 : Math.round(part * 1000.0 / whole) / 10.0;
    }
}
