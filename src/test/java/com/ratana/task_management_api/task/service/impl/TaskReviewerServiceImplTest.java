package com.ratana.task_management_api.task.service.impl;

import com.ratana.task_management_api.common.exception.BadRequestException;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.task.exception.UnauthorizedTaskAccessException;
import com.ratana.task_management_api.task.mapper.TaskMapper;
import com.ratana.task_management_api.task.repository.TaskRepository;
import com.ratana.task_management_api.task.service.TaskAuditService;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.enums.UserStatus;
import com.ratana.task_management_api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskReviewerServiceImplTest {

    @Mock private TaskRepository taskRepository;
    @Mock private UserRepository userRepository;
    @Mock private TaskAuditService taskAuditService;
    @Mock private TaskMapper taskMapper;

    private TaskReviewerServiceImpl service;
    private final User creator = user();
    private final User assignee = user();
    private final User reviewer = user();

    @BeforeEach
    void setUp() {
        service = new TaskReviewerServiceImpl(taskRepository, userRepository, taskAuditService, taskMapper);
    }

    private static User user() {
        User user = new User();
        user.setId(UUID.randomUUID());
        return user;
    }

    private static UserPrincipal principal(User user) {
        UserPrincipal principal = mock(UserPrincipal.class);
        when(principal.getId()).thenReturn(user.getId());
        return principal;
    }

    private Task givenTask() {
        Task task = Task.builder().id(UUID.randomUUID()).status(TaskStatus.IN_PROGRESS)
                .creator(creator).assignee(assignee).build();
        when(taskRepository.findById(task.getId())).thenReturn(Optional.of(task));
        return task;
    }

    @Test
    @DisplayName("No reviewer asked for: none, without a lookup")
    void resolve_none() {
        assertThat(service.resolveForNewTask(null, creator, List.of(assignee.getId()))).isNull();
        verify(userRepository, never()).findById(any());
    }

    @Test
    @DisplayName("The reviewer can't be the creator, someone doing the task, or inactive")
    void resolve_refusesCreatorWorkerAndInactive() {
        when(userRepository.findById(creator.getId())).thenReturn(Optional.of(creator));
        when(userRepository.findById(assignee.getId())).thenReturn(Optional.of(assignee));
        User inactive = user();
        inactive.setStatus(UserStatus.INACTIVE);
        when(userRepository.findById(inactive.getId())).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> service.resolveForNewTask(creator.getId(), creator, List.of(assignee.getId())))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.resolveForNewTask(assignee.getId(), creator, List.of(assignee.getId())))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.resolveForNewTask(inactive.getId(), creator, List.of(assignee.getId())))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("The creator names a reviewer; it is saved and audited")
    void setReviewer_byCreator() {
        Task task = givenTask();
        when(userRepository.findById(reviewer.getId())).thenReturn(Optional.of(reviewer));
        when(taskRepository.save(task)).thenReturn(task);

        service.setReviewer(task.getId(), reviewer.getId(), principal(creator));

        assertThat(task.getReviewer()).isSameAs(reviewer);
        assertThat(task.isReportedTo(reviewer.getId())).isTrue();
        verify(taskAuditService).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Nobody but the creator may choose the reviewer, not even the assignee")
    void setReviewer_notCreator_refused() {
        Task task = givenTask();

        assertThatThrownBy(() -> service.setReviewer(task.getId(), reviewer.getId(), principal(assignee)))
                .isInstanceOf(UnauthorizedTaskAccessException.class);
        verify(taskRepository, never()).save(any());
    }

    @Test
    @DisplayName("Clearing the reviewer leaves the review to the creator alone")
    void setReviewer_clear() {
        Task task = givenTask();
        task.setReviewer(reviewer);
        when(taskRepository.save(task)).thenReturn(task);

        service.setReviewer(task.getId(), null, principal(creator));

        assertThat(task.getReviewer()).isNull();
        assertThat(task.isReportedTo(reviewer.getId())).isFalse();
    }
}
