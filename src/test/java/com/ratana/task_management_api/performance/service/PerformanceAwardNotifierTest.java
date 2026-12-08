package com.ratana.task_management_api.performance.service;

import com.ratana.task_management_api.notification.service.NotificationService;
import com.ratana.task_management_api.performance.event.PerformanceAwardPublishedEvent;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PerformanceAwardNotifierTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PerformanceAwardNotifier notifier = new PerformanceAwardNotifier(userRepository, mock(NotificationService.class));
    private final UUID departmentId = UUID.randomUUID();
    private final User member = user("Dara");
    private final User manager = user("Mona");

    @Test
    @DisplayName("The department's manager is told even when they aren't a member of it")
    void managerOutsideTheDepartment() {
        when(userRepository.findByDepartmentId(departmentId)).thenReturn(List.of(member));
        when(userRepository.findById(manager.getId())).thenReturn(Optional.of(manager));

        assertThat(notifier.recipients(event(manager.getId()))).containsExactly(member, manager);
    }

    @Test
    @DisplayName("A manager who is a member is told once; no manager, only the members")
    void managerAlreadyAMember() {
        when(userRepository.findByDepartmentId(departmentId)).thenReturn(List.of(member, manager));

        assertThat(notifier.recipients(event(manager.getId()))).containsExactly(member, manager);
        assertThat(notifier.recipients(event(null))).containsExactly(member, manager);
        verify(userRepository, never()).findById(manager.getId());
    }

    private PerformanceAwardPublishedEvent event(UUID managerId) {
        return new PerformanceAwardPublishedEvent(UUID.randomUUID(), departmentId, managerId, "Top performers", "IT");
    }

    private static User user(String name) {
        User user = new User();
        user.setId(UUID.nameUUIDFromBytes(name.getBytes()));
        user.setFullName(name);
        return user;
    }
}
