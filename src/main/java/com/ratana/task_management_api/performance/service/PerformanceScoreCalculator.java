package com.ratana.task_management_api.performance.service;

import com.ratana.task_management_api.performance.config.PerformanceProperties;
import com.ratana.task_management_api.task.enums.Priority;
import com.ratana.task_management_api.task.enums.TaskStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Pure scoring rules, no database access. One person's tasks in a period become five 0-100
 * components, a weighted raw score, a fairness-adjusted score and a star rating.
 *
 * <p>Each task counts in exactly one period, decided by {@link #countingDate}: work delivered on time
 * counts when it was delivered; work delivered late, or not at all, counts when it was due. Cancelled
 * tasks, and tasks neither delivered nor past their due date, never count.
 */
@Component
@RequiredArgsConstructor
public class PerformanceScoreCalculator {

    private final PerformanceProperties properties;

    /**
     * What the score needs to know about one task.
     *
     * @param deliveredDate      date of the first submission, else the completion date, else null
     * @param lateWithReason     the first submission was late and gave a reason
     * @param rejections         rejected submissions on the task
     */
    public record TaskFacts(Priority priority, TaskStatus status, LocalDate createdDate, LocalDate startDate,
                            LocalDate dueDate, LocalDate deliveredDate, boolean lateWithReason, int rejections) {

        public boolean completed() {
            return TaskStatus.COMPLETED.contains(status);
        }

        /** Submitted and waiting on the reviewer, so whether it will be completed is not known yet. */
        public boolean awaitingReview() {
            return status == TaskStatus.IN_REVIEW;
        }
    }

    /** Component scores are 0-100 and null when there is nothing to measure them on. */
    public record MemberScore(int tasksCounted, int completed, int onTime, int late, int rejections, int overdue,
                              double weightedCompleted, Double onTimeRate, Double quality, Double completionRate,
                              Double overdueScore, Double speed, Double raw) {
    }

    /**
     * The score people see: the raw score adjusted for few tasks, with a rank and stars once enough tasks
     * count. {@code score} is null when nothing could be measured; {@code stars} is null when not rated.
     */
    public record Rating(Double score, boolean rated, Double stars) {
    }

    /** Whether a task belongs to the period [from, to]. */
    public boolean countsIn(TaskFacts task, LocalDate from, LocalDate to, LocalDate today) {
        if (task.status() == TaskStatus.CANCELLED) {
            return false;
        }
        LocalDate date = countingDate(task, today);
        return date != null && within(date, from, to);
    }

    /**
     * The date that puts a task in a period:
     * <ul>
     *   <li>delivered on time (or with no due date): the delivery date;</li>
     *   <li>delivered late, or overdue and not delivered: the due date;</li>
     *   <li>not delivered and not yet overdue: null, it doesn't count yet.</li>
     * </ul>
     * A late task therefore stays in the month it was due, before and after it is delivered, and never
     * counts in two months.
     */
    static LocalDate countingDate(TaskFacts task, LocalDate today) {
        LocalDate delivered = task.deliveredDate();
        LocalDate due = task.dueDate();
        boolean deliveredOnTime = delivered != null && (due == null || !delivered.isAfter(due));
        if (deliveredOnTime) {
            return delivered;
        }
        if (due != null && due.isBefore(today)) {
            return due;
        }
        return null;
    }

    public MemberScore score(List<TaskFacts> tasks, LocalDate today) {
        Tally tally = new Tally();
        for (TaskFacts task : tasks) {
            tally.add(task, today);
        }
        Double onTimeRate = tally.onTimeRate();
        Double quality = tally.quality();
        Double completionRate = tally.completionRate();
        Double overdueScore = tally.overdueScore();
        Double speed = tally.speed();
        Double raw = weightedAverage(onTimeRate, quality, completionRate, overdueScore, speed);

        return new MemberScore(tasks.size(), tally.completed, tally.onTime, tally.late, tally.rejections,
                tally.overdue, tally.completedWeight, round(onTimeRate), round(quality), round(completionRate),
                round(overdueScore), round(speed), raw);
    }

    /**
     * Running totals over a member's tasks, each weighted by priority. Components are null when there is
     * nothing to measure them on (no tasks, nothing delivered, no delivered task with a due date).
     */
    private final class Tally {
        private double totalWeight;
        /** Tasks whose outcome is known: everything except work waiting on a reviewer. */
        private double decidedWeight;
        private double completedWeight;
        private double overdueWeight;
        private double deliveredWeight;
        private double onTimeCredit;
        private double qualityPoints;
        private double speedWeight;
        private double speedPoints;
        private int completed;
        private int onTime;
        private int late;
        private int rejections;
        private int overdue;

        void add(TaskFacts task, LocalDate today) {
            double weight = properties.priorityWeight(task.priority());
            totalWeight += weight;
            if (!task.awaitingReview()) {
                decidedWeight += weight;
            }
            rejections += task.rejections();
            if (task.completed()) {
                completedWeight += weight;
                completed++;
            }
            if (isOverdue(task, today)) {
                overdueWeight += weight;
                overdue++;
            }
            if (task.deliveredDate() != null) {
                addDelivered(task, weight);
            }
        }

        /** Quality, punctuality (late with a reason earns partial credit) and speed of delivered work. */
        private void addDelivered(TaskFacts task, double weight) {
            deliveredWeight += weight;
            qualityPoints += weight * Math.max(0, 100 - properties.rejectionPenalty() * task.rejections());
            if (task.dueDate() == null || !task.deliveredDate().isAfter(task.dueDate())) {
                onTimeCredit += weight;
                onTime++;
            } else {
                late++;
                if (task.lateWithReason()) {
                    onTimeCredit += weight * properties.lateWithReasonCredit();
                }
            }
            if (task.dueDate() != null) {
                speedWeight += weight;
                speedPoints += weight * PerformanceScoreCalculator.speed(task);
            }
        }

        Double onTimeRate() {
            return deliveredWeight > 0 ? 100 * onTimeCredit / deliveredWeight : null;
        }

        Double quality() {
            return deliveredWeight > 0 ? qualityPoints / deliveredWeight : null;
        }

        /** Work waiting on a reviewer is left out: a slow review must not lower the assignee's score. */
        Double completionRate() {
            return decidedWeight > 0 ? 100 * completedWeight / decidedWeight : null;
        }

        Double overdueScore() {
            return totalWeight > 0 ? 100 - 100 * overdueWeight / totalWeight : null;
        }

        Double speed() {
            return speedWeight > 0 ? speedPoints / speedWeight : null;
        }
    }

    /** The configured component weights over the components that have a value; null when none has. */
    private Double weightedAverage(Double onTimeRate, Double quality, Double completionRate,
                                   Double overdueScore, Double speed) {
        double weightSum = 0;
        double pointSum = 0;
        double[][] parts = {
                {properties.onTimeWeight(), value(onTimeRate)},
                {properties.qualityWeight(), value(quality)},
                {properties.completionWeight(), value(completionRate)},
                {properties.overdueWeight(), value(overdueScore)},
                {properties.speedWeight(), value(speed)},
        };
        for (double[] part : parts) {
            if (!Double.isNaN(part[1])) {
                weightSum += part[0];
                pointSum += part[0] * part[1];
            }
        }
        return weightSum > 0 ? pointSum / weightSum : null;
    }

    /**
     * Blends a raw score with the fixed baseline: few tasks stay near the baseline, many tasks are
     * almost entirely the person's own result. A fixed baseline (not the department average) keeps a
     * handful of perfect tasks in a strong team from outranking a long record. Null without a raw score.
     */
    public Double adjust(Double raw, int tasksCounted) {
        if (raw == null) {
            return null;
        }
        double k = properties.fairnessTasks();
        return round((tasksCounted * raw + k * properties.fairnessBaseline()) / (tasksCounted + k));
    }

    /** The adjusted score, whether it is rated, and its stars. */
    public Rating rate(MemberScore memberScore) {
        Double score = adjust(memberScore.raw(), memberScore.tasksCounted());
        boolean rated = score != null && isRated(memberScore.tasksCounted());
        return new Rating(score, rated, rated ? stars(score) : null);
    }

    public boolean isRated(int tasksCounted) {
        return tasksCounted >= properties.minTasksForRating();
    }

    /** 1 to 5 in half steps. */
    public double stars(double score) {
        if (score >= 90) {
            return 5;
        }
        if (score >= 80) {
            return 4.5;
        }
        if (score >= 70) {
            return 4;
        }
        if (score >= 60) {
            return 3.5;
        }
        if (score >= 50) {
            return 3;
        }
        if (score >= 40) {
            return 2;
        }
        return 1;
    }

    private static boolean isOverdue(TaskFacts task, LocalDate today) {
        return task.dueDate() != null && task.dueDate().isBefore(today) && TaskStatus.OWES_WORK.contains(task.status());
    }

    /** Late = 0; on the due date = 50; submitted as soon as the task started = 100. */
    private static double speed(TaskFacts task) {
        long left = ChronoUnit.DAYS.between(task.deliveredDate(), task.dueDate());
        if (left < 0) {
            return 0;
        }
        LocalDate start = task.startDate() != null ? task.startDate() : task.createdDate();
        long allowed = start != null ? Math.max(1, ChronoUnit.DAYS.between(start, task.dueDate())) : 1;
        return 50 + 50 * Math.min(1.0, (double) left / allowed);
    }

    private static boolean within(LocalDate date, LocalDate from, LocalDate to) {
        return !date.isBefore(from) && !date.isAfter(to);
    }

    private static double value(Double component) {
        return component != null ? component : Double.NaN;
    }

    public static Double round(Double value) {
        return value != null ? Math.round(value * 10) / 10.0 : null;
    }
}
