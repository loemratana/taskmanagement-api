package com.ratana.task_management_api.performance.dto;

import com.ratana.task_management_api.performance.enums.PerformancePeriod;
import lombok.Builder;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** A ranking of a department, a position or the whole company for a date range, a month or a quarter. */
@Builder
public record PerformanceLeaderboardResponse(
        /* null when not limited to one department. */
        UUID departmentId,
        String departmentName,
        /* null when not limited to one position. */
        UUID positionId,
        String positionName,
        /* MONTHLY / QUARTERLY / YEARLY; null for a free date range (GET /performance/leaderboard). */
        PerformancePeriod period,
        LocalDate from,
        LocalDate to,
        /* Average raw score of the listed people with at least one counted task; null when nobody has one. */
        Double departmentAverage,
        int minTasksForRating,
        /* The configured component weights (relative); the raw score is their weighted average over the components that have a value. */
        Weights weights,
        /* Rated members by rank, then unrated members by name. */
        List<Entry> entries
) {

    @Builder
    public record Entry(
            /* 1-based; null while not rated yet. */
            Integer rank,
            UUID userId,
            String fullName,
            String avatarUrl,
            String positionName,
            boolean rated,
            /* Final 0-100 score after the fairness adjustment; null with no counted tasks. */
            Double score,
            /* 1 to 5 in half steps; null while not rated yet. */
            Double stars,
            Double rawScore,
            Counts counts,
            Components components
    ) {
    }

    @Builder
    public record Counts(int tasks, int completed, int onTime, int late, int rejections, int overdue) {
    }

    /** Relative weight of each component in the raw score; they need not add up to 100. */
    @Builder
    public record Weights(double onTime, double quality, double completion, double overdue, double speed) {
    }

    /** Each 0-100; null when there was nothing to measure. */
    @Builder
    public record Components(Double onTime, Double quality, Double completion, Double overdue, Double speed) {
    }
}
