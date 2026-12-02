package com.ratana.task_management_api.task.service;

import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.task.dto.response.ManagerAssignedKpiResponse;

/**
 * The manager dashboard's numbers over the tasks a manager assigned: status counts, overdue,
 * workload per member, top performers by completion, and completions over the last week.
 */
public interface TaskKpiService {

    /** KPIs over the active tasks the actor assigned (the manager dashboard). */
    ManagerAssignedKpiResponse assignedKpi(UserPrincipal actor);
}
