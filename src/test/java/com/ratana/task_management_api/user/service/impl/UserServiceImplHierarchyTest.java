package com.ratana.task_management_api.user.service.impl;

import com.ratana.task_management_api.common.exception.ResourceNotFoundException;
import com.ratana.task_management_api.organization.dto.response.EmployeeHierarchyResponse;
import com.ratana.task_management_api.organization.dto.response.OrgMemberResponse;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplHierarchyTest {

    @Mock private UserRepository userRepository;

    @InjectMocks private UserServiceImpl service;

    private static User user(String name, User manager) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setFullName(name);
        user.setManager(manager);
        return user;
    }

    @Test
    @DisplayName("Managers nearest-first above; the downline breadth-first below, with levels")
    void hierarchy_chainAndDownline() {
        User ceo = user("Ceo", null);
        User head = user("Head", ceo);
        User lead = user("Lead", head);
        User devA = user("DevA", lead);
        User devB = user("DevB", lead);
        User intern = user("Intern", devA);
        when(userRepository.findAllForOrgChart()).thenReturn(List.of(ceo, head, lead, devA, devB, intern));

        EmployeeHierarchyResponse response = service.getHierarchy(head.getId());

        assertThat(response.getLevel()).isEqualTo(1);
        assertThat(response.getManagementChain()).extracting(OrgMemberResponse::getFullName).containsExactly("Ceo");
        assertThat(response.getSubordinates()).extracting(OrgMemberResponse::getFullName)
                .containsExactly("Lead", "DevA", "DevB", "Intern");
        assertThat(response.getSubordinates()).extracting(OrgMemberResponse::getLevel)
                .containsExactly(1, 2, 2, 3);
    }

    @Test
    @DisplayName("A manager cycle in bad data doesn't loop forever")
    void hierarchy_cycleStops() {
        User a = user("A", null);
        User b = user("B", a);
        a.setManager(b);
        when(userRepository.findAllForOrgChart()).thenReturn(List.of(a, b));

        EmployeeHierarchyResponse response = service.getHierarchy(a.getId());

        assertThat(response.getManagementChain()).extracting(OrgMemberResponse::getFullName).containsExactly("B");
        assertThat(response.getSubordinates()).extracting(OrgMemberResponse::getFullName).containsExactly("B");
    }

    @Test
    @DisplayName("Unknown user -> 404")
    void hierarchy_unknownUser() {
        when(userRepository.findAllForOrgChart()).thenReturn(List.of());

        assertThatThrownBy(() -> service.getHierarchy(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
