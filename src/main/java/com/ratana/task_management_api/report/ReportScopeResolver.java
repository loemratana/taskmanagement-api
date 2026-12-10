package com.ratana.task_management_api.report;

import com.ratana.task_management_api.common.exception.BadRequestException;
import com.ratana.task_management_api.common.exception.ResourceNotFoundException;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.organization.entity.Position;
import com.ratana.task_management_api.organization.repository.DepartmentRepository;
import com.ratana.task_management_api.organization.repository.PositionRepository;
import com.ratana.task_management_api.report.dto.ReportFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Decides which department and position a caller may report on. One rule for every report and
 * performance endpoint:
 * <ul>
 *   <li>ADMIN, or anyone granted {@code reports:view:all}: any department and any position, or none of
 *       them (the whole company).</li>
 *   <li>Everyone else: their own department and the departments they manage. With no departmentId they
 *       get their own department; a department or position outside those is refused (403).</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class ReportScopeResolver {

    private static final String ROLE_ADMIN = "ADMIN";

    private final DepartmentRepository departmentRepository;
    private final PositionRepository positionRepository;

    public boolean canViewAll(UserPrincipal actor) {
        return actor != null && (actor.hasPermission(ReportPermissions.REPORTS_VIEW_ALL)
                || (actor.getRoles() != null && actor.getRoles().stream().anyMatch(ROLE_ADMIN::equalsIgnoreCase)));
    }

    public ReportScope resolve(UserPrincipal actor, ReportFilter filter) {
        ReportFilter f = filter != null ? filter : new ReportFilter();
        Position position = f.getPositionId() != null ? findPosition(f.getPositionId()) : null;
        UUID positionDepartmentId = position != null && position.getDepartment() != null
                ? position.getDepartment().getId() : null;

        if (canViewAll(actor)) {
            Department department = f.getDepartmentId() != null ? findDepartment(f.getDepartmentId()) : null;
            if (department != null && positionDepartmentId != null && !positionDepartmentId.equals(department.getId())) {
                throw new BadRequestException("Position " + position.getName() + " is not in department "
                        + department.getName() + ".");
            }
            return new ReportScope(department, position, true);
        }

        Set<UUID> allowed = allowedDepartments(actor);
        UUID departmentId = f.getDepartmentId() != null ? f.getDepartmentId() : defaultDepartment(actor, allowed);
        if (!allowed.contains(departmentId)) {
            throw new AccessDeniedException("You may only view reports for your own department.");
        }
        if (positionDepartmentId != null && !positionDepartmentId.equals(departmentId)) {
            throw new AccessDeniedException("You may only view reports for positions in your own department.");
        }
        return new ReportScope(findDepartment(departmentId), position, false);
    }

    /** Own department first, then the active departments the caller manages. */
    private Set<UUID> allowedDepartments(UserPrincipal actor) {
        Set<UUID> ids = new LinkedHashSet<>();
        if (actor == null) {
            return ids;
        }
        if (actor.getDepartmentId() != null) {
            ids.add(actor.getDepartmentId());
        }
        ids.addAll(departmentRepository.findActiveIdsByManagerId(actor.getId()));
        return ids;
    }

    private static UUID defaultDepartment(UserPrincipal actor, Set<UUID> allowed) {
        if (actor != null && actor.getDepartmentId() != null) {
            return actor.getDepartmentId();
        }
        if (allowed.size() == 1) {
            return allowed.iterator().next();
        }
        throw new BadRequestException("You don't belong to a department, so departmentId is required.");
    }

    private Department findDepartment(UUID id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + id));
    }

    private Position findPosition(UUID id) {
        return positionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Position not found: " + id));
    }
}
