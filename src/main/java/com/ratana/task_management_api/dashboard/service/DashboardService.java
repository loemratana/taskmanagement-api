package com.ratana.task_management_api.dashboard.service;

import com.ratana.task_management_api.dashboard.dto.request.DashboardFilter;
import com.ratana.task_management_api.dashboard.dto.response.DashboardSummaryResponse;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;

import static com.ratana.task_management_api.dashboard.specification.DashboardSpecification.*;

/**
 * Dashboard summary in a handful of queries, since each one is a network round trip:
 * <ol>
 *   <li>one GROUP BY department, status: every count, the status breakdown and the department chart;</li>
 *   <li>one GROUP BY role (admin only): employee and manager totals;</li>
 *   <li>the 20 newest tasks with their people joined in (no count query), plus the mapper's
 *       batched loads of assignments/subtasks.</li>
 * </ol>
 * The caller's roles come from the request principal and the department list from the cache.
 */
public interface DashboardService {

    DashboardSummaryResponse getSummary(UserPrincipal principal, DashboardFilter filter);
}
