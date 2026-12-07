package com.ratana.task_management_api.user.dto.response;

import lombok.Builder;

import java.time.LocalDate;
import java.util.List;

/**
 * The signed-in person's own momentum: their on-time streak and a recap of this week next to last
 * week. A task counts on the day it was delivered (first submission, or completion when it was closed
 * without one), in the business timezone.
 */
@Builder
public record UserProgressResponse(
        Streak streak,
        WeekRecap thisWeek,
        WeekRecap lastWeek
) {

    /** Deliveries in a row that were on or before their due date (a task without one counts as on time). */
    @Builder
    public record Streak(
            /* The run that is still going: ends at the latest delivery. 0 when the latest was late. */
            int current,
            int best,
            /* Day of the latest delivery; null when nothing was ever delivered. */
            LocalDate lastDeliveredOn
    ) {
    }

    /** One Monday–Sunday week. */
    @Builder
    public record WeekRecap(
            LocalDate from,
            LocalDate to,
            /* Tasks first delivered this week. */
            int delivered,
            int onTime,
            int late,
            /* Submissions approved this week (by the reviewer's decision time). */
            int approved,
            /* Submissions sent back for changes this week. */
            int rejected,
            /* Deliveries per day, Monday first (7 values). */
            List<Integer> deliveredPerDay
    ) {
    }
}
