package com.ratana.task_management_api.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * The organisation filter every report and performance endpoint shares. Both fields are optional and
 * combine with AND. Who may use which values is decided by {@code ReportScopeResolver}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReportFilter {

    @Schema(description = "Only people in this department")
    private UUID departmentId;

    @Schema(description = "Only people holding this position")
    private UUID positionId;
}
