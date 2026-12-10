package com.ratana.task_management_api.dashboard.dto.request;

import com.ratana.task_management_api.report.dto.ReportFilter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.UUID;

/** The shared department/position filter plus the dashboard's own fields. All optional, combined with AND. */
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class DashboardFilter extends ReportFilter {

    @Schema(description = "Only tasks this user assigned")
    private UUID managerId;

    @Schema(description = "Only tasks assigned to this user (primary assignee or collaborator)")
    private UUID employeeId;

    @Schema(description = "Created on or after this day (yyyy-MM-dd, business timezone)")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @Schema(description = "Created on or before this day (yyyy-MM-dd, business timezone)")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
