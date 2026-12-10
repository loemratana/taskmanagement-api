package com.ratana.task_management_api.performance.service;

import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.performance.dto.PerformanceLeaderboardResponse;
import com.ratana.task_management_api.performance.enums.PerformancePeriod;
import com.ratana.task_management_api.report.dto.ReportFilter;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Ranking of a department, a position or the whole company for a date range, a month or a quarter. Scoring rules live in
 * {@link PerformanceScoreCalculator}; this class loads the data and orders the result.
 */
public interface PerformanceLeaderboardService {

    /** A resolved period: [from, to] inclusive. {@code type} is null for a free date range. */
    record Period(PerformancePeriod type, LocalDate from, LocalDate to) {
    }

    /**
     * Internal (award scheduler): no permission check.
     *
     * @param departmentId null = the caller's own department (then {@code actor} is required)
     * @param number       month (1-12) or quarter (1-4); null = the current one; ignored for YEARLY
     * @param limit        null = everyone
     */
    PerformanceLeaderboardResponse leaderboard(UUID departmentId, PerformancePeriod periodType, Integer year, Integer number, Integer limit, UserPrincipal actor);

    /**
     * Ranking over any date range, both ends inclusive; the response's {@code period} is null. Who may
     * use which department and position follows {@link com.ratana.task_management_api.report.ReportScopeResolver}:
     * with neither given, a caller who may view every report gets the whole company, anyone else their
     * own department.
     *
     * @param from null = the first day of the current month
     * @param to   null = the last day of the current month
     */
    PerformanceLeaderboardResponse leaderboard(ReportFilter filter, LocalDate from, LocalDate to, Integer limit, UserPrincipal actor);
}
