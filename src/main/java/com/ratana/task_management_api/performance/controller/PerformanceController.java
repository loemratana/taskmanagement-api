package com.ratana.task_management_api.performance.controller;

import com.ratana.task_management_api.common.response.ApiResponse;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.performance.dto.PerformanceLeaderboardResponse;
import com.ratana.task_management_api.performance.service.PerformanceLeaderboardService;
import com.ratana.task_management_api.report.ReportPermissions;
import com.ratana.task_management_api.report.dto.ReportFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/performance")
@Tag(name = "Performance", description = "Top performers and star ratings by department and position")
@SecurityRequirement(name = "bearerAuth")
public class PerformanceController {

    private final PerformanceLeaderboardService leaderboardService;

    @GetMapping(value = "/leaderboard", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Top performers between two dates, by department and/or position",
            description = "ADMIN and anyone granted " + ReportPermissions.REPORTS_VIEW_ALL + " may rank any department, "
                    + "any position, or both; with neither, the whole company. Everyone else ranks their own department "
                    + "(the default) or one they manage, optionally narrowed to a position in it (403 otherwise). "
                    + "Score 0-100 = on time 30% + quality (rejections) 25% "
                    + "+ completion 20% + overdue 15% + speed 10%, weighted by task priority and blended with a fixed "
                    + "baseline for people with few tasks, so scores compare across departments. Stars 1-5 in half steps. People with fewer than "
                    + "minTasksForRating counted tasks are listed unrated at the end.")
    public ResponseEntity<ApiResponse<PerformanceLeaderboardResponse>> leaderboard(
            @ParameterObject @ModelAttribute ReportFilter filter,
            @Parameter(description = "First day, inclusive (yyyy-MM-dd). Default: first day of the current month")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Last day, inclusive (yyyy-MM-dd). Default: last day of the current month")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "Return only the first N entries (e.g. 10 for a top-10)")
            @RequestParam(required = false) Integer limit,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success(leaderboardService.leaderboard(filter, from, to, limit, actor)));
    }
}
