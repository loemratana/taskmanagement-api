package com.ratana.task_management_api.task.service;

import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.task.dto.response.ManagerAssignedKpiResponse;
import com.ratana.task_management_api.report.dto.ReportFilter;

import java.time.LocalDate;

/**
 * The manager dashboard's numbers over the tasks a manager assigned: status counts, overdue,
 * workload per member, top performers by completion, and completions over the last week.
 */
public interface TaskKpiService {

    /**
     * KPIs for the active tasks the actor assigned (the manager dashboard). {@code filter} narrows them to a
     * department (the task's) and/or position (the assignee's); {@code from}/{@code to} (nullable,
     * inclusive) limit them by due date.
     */
    ManagerAssignedKpiResponse assignedKpi(UserPrincipal actor, ReportFilter filter, LocalDate from, LocalDate to);
}
