package com.ratana.task_management_api.task.service;

import com.ratana.task_management_api.task.workflow.TaskWorkflowService;
import com.ratana.task_management_api.task.dto.response.TaskCountsResponse;
import com.ratana.task_management_api.task.dto.request.AssignMultipleUsersRequest;
import com.ratana.task_management_api.task.dto.request.AssignTaskRequest;
import com.ratana.task_management_api.task.dto.request.CreateTaskRequest;
import com.ratana.task_management_api.task.dto.request.TaskFilterRequest;
import com.ratana.task_management_api.task.dto.request.UpdateTaskRequest;
import com.ratana.task_management_api.task.dto.response.ManagerAssignedKpiResponse;
import com.ratana.task_management_api.common.pagination.PageResponse;
import com.ratana.task_management_api.task.dto.response.TaskAssignmentResponse;
import com.ratana.task_management_api.task.dto.response.TaskResponse;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.report.dto.ReportFilter;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Domain task operations. Authorization is delegated to {@link TaskAuthorizationService}
 * / {@link TaskWorkflowService}; notifications are triggered only via domain events.
 */
public interface TaskService {

    TaskResponse createTask(CreateTaskRequest request, UserPrincipal userPrincipal);

    TaskResponse assignTask(UUID taskId, AssignTaskRequest assignTaskRequest);

    TaskResponse assignTask(UUID taskId, UUID userId);

    TaskResponse updateOwnTask(UUID taskId, UpdateTaskRequest updateTaskRequest);

    TaskResponse changeStatus(UUID id, String status);

    /** {@code reason} is required when reopening a DONE/CANCELLED task, optional otherwise. */
    TaskResponse changeStatus(UUID id, String status, String reason);

    /**
     * Admin escape hatch outside the status graph (e.g. fixing a task stuck after a data error).
     * Requires a reason and is always audited as STATUS_OVERRIDDEN. Refused while a submission is
     * pending, so a submission can never be left PENDING on a task that is no longer in review.
     */
    TaskResponse overrideStatus(UUID id, String status, String reason);

    TaskResponse getTask(UUID taskId, UserPrincipal userPrincipal);

    /** Soft-deletes the task and its subtasks (is_active = false). Archived tasks behave as not found. */
    void archiveTask(UUID taskId, UserPrincipal userPrincipal);

    PageResponse<TaskResponse> searchTasks(TaskFilterRequest filter, Pageable pageable, UserPrincipal userPrincipal);

    /** Exact counts per status (plus total and overdue) for the same tasks searchTasks would return. */
    TaskCountsResponse countTasks(TaskFilterRequest filter, UserPrincipal userPrincipal);

    List<TaskAssignmentResponse> assignAdditionalUsers(UUID taskId, AssignMultipleUsersRequest request);

    /** KPIs for tasks the caller assigned, narrowed by {@code filter} and by due date ({@code from}/{@code to}, nullable). */
    ManagerAssignedKpiResponse getAssignedKpi(UserPrincipal userPrincipal, ReportFilter filter, LocalDate from, LocalDate to);
}
