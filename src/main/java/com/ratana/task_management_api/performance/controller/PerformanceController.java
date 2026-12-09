package com.ratana.task_management_api.performance.controller;

import com.ratana.task_management_api.common.response.ApiResponse;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.performance.dto.PerformanceLeaderboardResponse;
import com.ratana.task_management_api.performance.service.PerformanceLeaderboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/performance")
@Tag(name = "Performance", description = "Department top performers and star ratings")
@SecurityRequirement(name = "bearerAuth")
public class PerformanceController {

    private final PerformanceLeaderboardService leaderboardService;

    @GetMapping(value = "/leaderboard", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Department top performers between two dates",
            description = "Open to every signed-in user. Score 0-100 = on time 30% + quality (rejections) 25% "
                    + "+ completion 20% + overdue 15% + speed 10%, weighted by task priority and blended with the "
                    + "department average for people with few tasks. Stars 1-5 in half steps. People with fewer than "
                    + "minTasksForRating counted tasks are listed unrated at the end.")
    public ResponseEntity<ApiResponse<PerformanceLeaderboardResponse>> leaderboard(
            @Parameter(description = "Default: your own department") @RequestParam(required = false) UUID departmentId,
            @Parameter(description = "First day, inclusive (yyyy-MM-dd). Default: first day of the current month")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Last day, inclusive (yyyy-MM-dd). Default: last day of the current month")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "Return only the first N entries (e.g. 10 for a top-10)")
            @RequestParam(required = false) Integer limit,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success(leaderboardService.leaderboard(departmentId, from, to, limit, actor)));
    }
}
