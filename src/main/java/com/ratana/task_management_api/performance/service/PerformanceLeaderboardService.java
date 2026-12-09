package com.ratana.task_management_api.performance.service;

import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.performance.dto.PerformanceLeaderboardResponse;
import com.ratana.task_management_api.performance.enums.PerformancePeriod;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Department ranking for a date range, a month or a quarter, visible to every signed-in user. Scoring rules live in
 * {@link PerformanceScoreCalculator}; this class loads the data and orders the result.
 */
public interface PerformanceLeaderboardService {

    /** A resolved period: [from, to] inclusive. {@code type} is null for a free date range. */
    record Period(PerformancePeriod type, LocalDate from, LocalDate to) {
    }

    /**
     * @param departmentId null = the caller's own department (then {@code actor} is required)
     * @param number       month (1-12) or quarter (1-4); null = the current one; ignored for YEARLY
     * @param limit        null = everyone
     */
    PerformanceLeaderboardResponse leaderboard(UUID departmentId, PerformancePeriod periodType, Integer year, Integer number, Integer limit, UserPrincipal actor);

    /**
     * Ranking over any date range, both ends inclusive; the response's {@code period} is null.
     *
     * @param from null = the first day of the current month
     * @param to   null = the last day of the current month
     */
    PerformanceLeaderboardResponse leaderboard(UUID departmentId, LocalDate from, LocalDate to, Integer limit, UserPrincipal actor);
}
