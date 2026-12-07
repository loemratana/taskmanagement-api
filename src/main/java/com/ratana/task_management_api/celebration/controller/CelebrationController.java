package com.ratana.task_management_api.celebration.controller;

import com.ratana.task_management_api.celebration.dto.CelebrationResponse;
import com.ratana.task_management_api.celebration.dto.CelebrationWishResponse;
import com.ratana.task_management_api.celebration.dto.SendWishRequest;
import com.ratana.task_management_api.celebration.service.CelebrationService;
import com.ratana.task_management_api.common.response.ApiResponse;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/celebrations")
@Tag(name = "Celebrations", description = "Birthdays and top performers, with wishes and gifts from teammates")
@SecurityRequirement(name = "bearerAuth")
public class CelebrationController {

    private final CelebrationService celebrationService;

    @GetMapping(value = "/today", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Today's celebrations around you",
            description = "Birthdays today in your department, your manager and your direct reports (yours included), "
                    + "and the top 3 of your department's awards published in the last 7 days, with the wishes sent so far.")
    public ResponseEntity<ApiResponse<List<CelebrationResponse>>> today(@AuthenticationPrincipal UserPrincipal viewer) {
        return ResponseEntity.ok(ApiResponse.success(celebrationService.today(viewer)));
    }

    @PostMapping(value = "/wishes", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Send a wish and gift",
            description = "For one of today's celebrations; one wish per person per celebration (409 on a second). "
                    + "The person gets an in-app and push notification.")
    public ResponseEntity<ApiResponse<CelebrationWishResponse>> sendWish(@AuthenticationPrincipal UserPrincipal sender,
                                                                         @Valid @RequestBody SendWishRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(celebrationService.sendWish(sender, request)));
    }
}
