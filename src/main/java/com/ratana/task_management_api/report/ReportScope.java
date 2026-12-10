package com.ratana.task_management_api.report;

import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.organization.entity.Position;

import java.util.UUID;

/**
 * A report filter after the permission check, with the department and position it names loaded.
 *
 * @param department null = every department
 * @param position   null = every position
 * @param viewAll    the caller may see the whole company (ADMIN or reports:view:all)
 */
public record ReportScope(Department department, Position position, boolean viewAll) {

    public UUID departmentId() {
        return department != null ? department.getId() : null;
    }

    public UUID positionId() {
        return position != null ? position.getId() : null;
    }
}
