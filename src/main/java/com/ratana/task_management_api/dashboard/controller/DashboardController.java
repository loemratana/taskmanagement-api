package com.ratana.task_management_api.dashboard.controller;

import com.ratana.task_management_api.dashboard.dto.request.DashboardFilter;
import com.ratana.task_management_api.common.response.ApiResponse;
import com.ratana.task_management_api.dashboard.dto.response.DashboardSummaryResponse;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.dashboard.service.DashboardService;
import com.ratana.task_management_api.report.ReportPermissions;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "Aggregate stats for the admin dashboard")
@SecurityRequirement(name = "bearerAuth")
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(
            summary = "Get admin dashboard summary",
            description = "Real-time aggregate stats (task counts, status/department breakdowns, " +
                    "recent tasks, and a synthesized recent-activity feed) computed server-side in one call. " +
                    "For ADMIN and anyone granted " + ReportPermissions.REPORTS_VIEW_ALL + ". Optional filters: " +
                    "departmentId, positionId (the assignee's position), managerId (tasks that user assigned), " +
                    "employeeId (tasks assigned to that user), and a createdAt date range. Every count, overdue " +
                    "included, respects the filters."
    )
    @PreAuthorize(ReportPermissions.CAN_VIEW_ALL_REPORTS)
    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<DashboardSummaryResponse>> getSummary(
            @AuthenticationPrincipal UserPrincipal principal,
            @ParameterObject @ModelAttribute DashboardFilter filter) {
        return ResponseEntity.ok(ApiResponse.success(dashboardService.getSummary(principal, filter)));
    }
}
