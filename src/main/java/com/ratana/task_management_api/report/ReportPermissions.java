package com.ratana.task_management_api.report;

public final class ReportPermissions {

    private ReportPermissions() {
    }

    /**
     * See every report and performance ranking across the company, filtered by any department or
     * position. Seeded in V35 and granted to ADMIN; grant it to any other role (HR, a reporting role)
     * that needs the same view. The ADMIN role is always treated as holding it.
     */
    public static final String REPORTS_VIEW_ALL = "reports:view:all";

    /** For {@code @PreAuthorize}: ADMIN or anyone granted {@link #REPORTS_VIEW_ALL}. */
    public static final String CAN_VIEW_ALL_REPORTS = "hasRole('ADMIN') or hasAuthority('" + REPORTS_VIEW_ALL + "')";
}
