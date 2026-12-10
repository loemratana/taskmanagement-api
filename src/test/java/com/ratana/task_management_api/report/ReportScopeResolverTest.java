package com.ratana.task_management_api.report;

import com.ratana.task_management_api.common.exception.BadRequestException;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.organization.entity.Position;
import com.ratana.task_management_api.organization.repository.DepartmentRepository;
import com.ratana.task_management_api.organization.repository.PositionRepository;
import com.ratana.task_management_api.report.dto.ReportFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReportScopeResolverTest {

    private final DepartmentRepository departmentRepository = mock(DepartmentRepository.class);
    private final PositionRepository positionRepository = mock(PositionRepository.class);
    private final ReportScopeResolver resolver = new ReportScopeResolver(departmentRepository, positionRepository);

    private final UserPrincipal actor = mock(UserPrincipal.class);
    private final Department it = department("IT");
    private final Department hr = department("HR");
    private final Department sales = department("Sales");
    private final Position developer = position("Developer", it);
    private final Position recruiter = position("Recruiter", hr);

    private static Department department(String name) {
        Department department = new Department();
        department.setId(UUID.randomUUID());
        department.setName(name);
        return department;
    }

    private static Position position(String name, Department department) {
        Position position = new Position();
        position.setId(UUID.randomUUID());
        position.setName(name);
        position.setDepartment(department);
        return position;
    }

    @BeforeEach
    void setUp() {
        for (Department department : List.of(it, hr, sales)) {
            when(departmentRepository.findById(department.getId())).thenReturn(Optional.of(department));
        }
        for (Position position : List.of(developer, recruiter)) {
            when(positionRepository.findById(position.getId())).thenReturn(Optional.of(position));
        }
        when(actor.getId()).thenReturn(UUID.randomUUID());
        when(actor.getDepartmentId()).thenReturn(it.getId());
        when(actor.getRoles()).thenReturn(Set.of("EMPLOYEE"));
        when(departmentRepository.findActiveIdsByManagerId(actor.getId())).thenReturn(List.of(hr.getId()));
    }

    @Test
    @DisplayName("ADMIN role sees every department without the permission")
    void adminRole_viewsAll() {
        when(actor.getRoles()).thenReturn(Set.of("ADMIN"));
        ReportScope scope = resolver.resolve(actor, new ReportFilter());
        assertThat(scope.viewAll()).isTrue();
        assertThat(scope.department()).isNull();
        assertThat(scope.position()).isNull();
    }

    @Test
    @DisplayName("reports:view:all may pick any department and position")
    void permission_anyDepartment() {
        when(actor.hasPermission(ReportPermissions.REPORTS_VIEW_ALL)).thenReturn(true);
        ReportScope scope = resolver.resolve(actor, new ReportFilter(sales.getId(), null));
        assertThat(scope.departmentId()).isEqualTo(sales.getId());
    }

    @Test
    @DisplayName("A position from another department than the one named is a bad request")
    void permission_positionOutsideDepartment() {
        when(actor.hasPermission(ReportPermissions.REPORTS_VIEW_ALL)).thenReturn(true);
        assertThatThrownBy(() -> resolver.resolve(actor, new ReportFilter(sales.getId(), developer.getId())))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Without the permission: own department by default, managed departments allowed, others refused")
    void noPermission_limitedToOwnAndManaged() {
        assertThat(resolver.resolve(actor, new ReportFilter()).departmentId()).isEqualTo(it.getId());
        assertThat(resolver.resolve(actor, new ReportFilter(hr.getId(), recruiter.getId())).positionId())
                .isEqualTo(recruiter.getId());
        assertThatThrownBy(() -> resolver.resolve(actor, new ReportFilter(sales.getId(), null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Without the permission, a position outside the chosen department is refused")
    void noPermission_foreignPosition() {
        assertThatThrownBy(() -> resolver.resolve(actor, new ReportFilter(null, recruiter.getId())))
                .isInstanceOf(AccessDeniedException.class);
    }
}
