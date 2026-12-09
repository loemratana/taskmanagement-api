package com.ratana.task_management_api.performance.service;

import com.ratana.task_management_api.performance.config.PerformanceProperties;
import com.ratana.task_management_api.performance.service.PerformanceScoreCalculator.TaskFacts;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.entity.TaskAssignment;
import com.ratana.task_management_api.task.entity.TaskSubmission;
import com.ratana.task_management_api.task.enums.SubmissionStatus;
import com.ratana.task_management_api.task.repository.TaskRepository;
import com.ratana.task_management_api.task.repository.TaskSubmissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Loads the tasks that count toward people's performance scores in a period. The department
 * leaderboard and the personal performance page both use it, so a person gets the same score on both.
 */
@Component
@RequiredArgsConstructor
public class PerformanceFactsLoader {

    private final TaskRepository taskRepository;
    private final TaskSubmissionRepository submissionRepository;
    private final PerformanceScoreCalculator calculator;
    private final PerformanceProperties properties;

    /** Each person's tasks that count in [from, to]. People with no counted task are not in the map. */
    public Map<UUID, List<TaskFacts>> factsByPerson(Set<UUID> personIds, LocalDate from, LocalDate to,
                                                    LocalDate today) {
        if (personIds.isEmpty()) {
            return Map.of();
        }
        List<Task> tasks = taskRepository.findActiveForPerformance(personIds);
        if (tasks.isEmpty()) {
            return Map.of();
        }
        Map<UUID, List<TaskSubmission>> submissionsByTask = submissionRepository
                .findByTaskIds(tasks.stream().map(Task::getId).toList()).stream()
                .collect(Collectors.groupingBy(submission -> submission.getTask().getId()));

        Map<UUID, List<TaskFacts>> factsByPerson = new HashMap<>();
        for (Task task : tasks) {
            TaskFacts facts = toFacts(task, submissionsByTask.getOrDefault(task.getId(), List.of()));
            if (!calculator.countsIn(facts, from, to, today)) {
                continue;
            }
            for (UUID participant : participants(task)) {
                if (personIds.contains(participant)) {
                    factsByPerson.computeIfAbsent(participant, id -> new ArrayList<>()).add(facts);
                }
            }
        }
        return factsByPerson;
    }

    /** The primary assignee, and the collaborators when they share the credit. */
    private Set<UUID> participants(Task task) {
        Set<UUID> ids = new LinkedHashSet<>();
        if (task.getAssignee() != null) {
            ids.add(task.getAssignee().getId());
        }
        if (properties.countCollaborators() && task.getAssignments() != null) {
            for (TaskAssignment assignment : task.getAssignments()) {
                if (assignment.getUser() != null) {
                    ids.add(assignment.getUser().getId());
                }
            }
        }
        return ids;
    }

    private TaskFacts toFacts(Task task, List<TaskSubmission> submissions) {
        TaskSubmission first = submissions.stream()
                .filter(submission -> submission.getSubmittedAt() != null)
                .min(Comparator.comparing(TaskSubmission::getSubmittedAt))
                .orElse(null);
        int rejections = (int) submissions.stream()
                .filter(submission -> submission.getStatus() == SubmissionStatus.REJECTED)
                .count();
        // Tasks finished without any submission (older data, admin overrides) are delivered when completed.
        LocalDate delivered = first != null ? date(first.getSubmittedAt()) : date(task.getCompletedAt());
        boolean lateWithReason = first != null && first.isLate() && first.getLateReason() != null;
        return new TaskFacts(task.getPriority(), task.getStatus(), date(task.getCreatedAt()), task.getStartDate(),
                task.getDueDate(), delivered, lateWithReason, rejections);
    }

    private LocalDate date(Instant instant) {
        return instant != null ? instant.atZone(properties.zone()).toLocalDate() : null;
    }
}
