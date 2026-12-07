package com.ratana.task_management_api.user.service.impl;

import com.ratana.task_management_api.common.time.BusinessClock;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.entity.TaskSubmission;
import com.ratana.task_management_api.task.enums.SubmissionStatus;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.task.repository.TaskRepository;
import com.ratana.task_management_api.task.repository.TaskSubmissionRepository;
import com.ratana.task_management_api.user.dto.response.UserProgressResponse;
import com.ratana.task_management_api.user.service.UserProgressService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class UserProgressServiceImpl implements UserProgressService {

    private final TaskRepository taskRepository;
    private final TaskSubmissionRepository submissionRepository;
    private final BusinessClock businessClock;

    /** One delivered task: the day it was handed in and whether that was on time. */
    record Delivery(Instant at, LocalDate on, boolean onTime) {
    }

    @Override
    @Transactional(readOnly = true)
    public UserProgressResponse getProgress(UUID userId) {
        List<TaskSubmission> submissions = submissionRepository.findAllBySubmittedById(userId);
        List<Delivery> deliveries = deliveries(taskRepository.findActiveByParticipant(userId), submissions);

        LocalDate monday = businessClock.today().with(DayOfWeek.MONDAY);
        UserProgressResponse response = UserProgressResponse.builder()
                .streak(streak(deliveries))
                .thisWeek(week(monday, deliveries, submissions))
                .lastWeek(week(monday.minusWeeks(1), deliveries, submissions))
                .build();
        log.debug("Progress for user {}: streak {}, {} delivered this week",
                userId, response.streak().current(), response.thisWeek().delivered());
        return response;
    }

    /**
     * Each task's delivery, oldest first: its first submission by the person, or its completion time
     * when it was closed without one. Group parents (each member works on their own copy) and
     * cancelled tasks don't count; nor do tasks not delivered yet.
     */
    List<Delivery> deliveries(List<Task> tasks, List<TaskSubmission> submissions) {
        Map<UUID, Instant> firstSubmission = submissions.stream()
                .filter(submission -> submission.getSubmittedAt() != null)
                .collect(Collectors.toMap(submission -> submission.getTask().getId(), TaskSubmission::getSubmittedAt,
                        (a, b) -> a.isBefore(b) ? a : b));

        List<Delivery> deliveries = new ArrayList<>();
        for (Task task : tasks) {
            if (task.isGroupTask() || task.getStatus() == TaskStatus.CANCELLED) {
                continue;
            }
            Instant at = firstSubmission.get(task.getId());
            if (at == null && task.getStatus() != null && task.getStatus().isCompleted()) {
                at = task.getCompletedAt();
            }
            if (at == null) {
                continue;
            }
            LocalDate on = businessClock.dateOf(at);
            deliveries.add(new Delivery(at, on, task.getDueDate() == null || !on.isAfter(task.getDueDate())));
        }
        deliveries.sort(Comparator.comparing(Delivery::at));
        return deliveries;
    }

    /** Runs of on-time deliveries: the one ending at the latest delivery, and the longest ever. */
    static UserProgressResponse.Streak streak(List<Delivery> deliveries) {
        int run = 0;
        int best = 0;
        for (Delivery delivery : deliveries) {
            run = delivery.onTime() ? run + 1 : 0;
            best = Math.max(best, run);
        }
        return UserProgressResponse.Streak.builder()
                .current(run)
                .best(best)
                .lastDeliveredOn(deliveries.isEmpty() ? null : deliveries.get(deliveries.size() - 1).on())
                .build();
    }

    /** Deliveries and review decisions in the Monday–Sunday week starting {@code monday}. */
    UserProgressResponse.WeekRecap week(LocalDate monday, List<Delivery> deliveries, List<TaskSubmission> submissions) {
        LocalDate sunday = monday.plusDays(6);
        List<Delivery> inWeek = deliveries.stream()
                .filter(delivery -> !delivery.on().isBefore(monday) && !delivery.on().isAfter(sunday))
                .toList();

        List<Integer> perDay = new ArrayList<>(List.of(0, 0, 0, 0, 0, 0, 0));
        for (Delivery delivery : inWeek) {
            int day = delivery.on().getDayOfWeek().getValue() - 1;
            perDay.set(day, perDay.get(day) + 1);
        }
        int onTime = (int) inWeek.stream().filter(Delivery::onTime).count();

        return UserProgressResponse.WeekRecap.builder()
                .from(monday)
                .to(sunday)
                .delivered(inWeek.size())
                .onTime(onTime)
                .late(inWeek.size() - onTime)
                .approved(reviewedInWeek(submissions, SubmissionStatus.APPROVED, monday, sunday))
                .rejected(reviewedInWeek(submissions, SubmissionStatus.REJECTED, monday, sunday))
                .deliveredPerDay(perDay)
                .build();
    }

    private int reviewedInWeek(List<TaskSubmission> submissions, SubmissionStatus status, LocalDate from, LocalDate to) {
        return (int) submissions.stream()
                .filter(submission -> submission.getStatus() == status && submission.getReviewedAt() != null)
                .map(submission -> businessClock.dateOf(submission.getReviewedAt()))
                .filter(day -> !day.isBefore(from) && !day.isAfter(to))
                .count();
    }
}
