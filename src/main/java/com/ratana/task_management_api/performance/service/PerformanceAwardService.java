package com.ratana.task_management_api.performance.service;

import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.performance.dto.PerformanceAwardResponse;
import com.ratana.task_management_api.performance.entity.PerformanceAward;
import com.ratana.task_management_api.performance.enums.PerformancePeriod;

import java.util.List;
import java.util.UUID;

/**
 * Monthly and yearly top-performer announcements. {@link #publish} freezes each department's
 * ranking into a {@link PerformanceAward} and notifies its members; the app shows each award as
 * a popup until the user closes it.
 */
public interface PerformanceAwardService {

    /** Scheduler, 1st of the month 09:00: last month's top performers. */
    int publishPreviousMonth();

    /** Scheduler, 2 January 09:00: last year's top performers. */
    int publishPreviousYear();

    /**
     * Publishes one award per active department for a finished period. Departments that already have
     * this award, or where nobody was rated, are skipped, so running it twice is harmless.
     *
     * @return how many awards were published
     */
    int publish(PerformancePeriod period, int year, Integer number);

    /** Awards for the caller's department they haven't closed yet, newest first, each with the top 3. */
    List<PerformanceAwardResponse> pending(UserPrincipal actor);

    /** The full frozen ranking ("See all"). Open to every signed-in user, like the leaderboard. */
    PerformanceAwardResponse get(UUID awardId, UserPrincipal actor);

    /** The caller closed the popup. Idempotent. */
    void markSeen(UUID awardId, UserPrincipal actor);
}
