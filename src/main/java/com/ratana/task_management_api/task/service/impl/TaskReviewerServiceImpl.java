package com.ratana.task_management_api.task.service.impl;

import com.ratana.task_management_api.common.exception.BadRequestException;
import com.ratana.task_management_api.common.exception.ResourceNotFoundException;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.task.dto.response.TaskResponse;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.entity.TaskAssignment;
import com.ratana.task_management_api.task.enums.TaskAuditAction;
import com.ratana.task_management_api.task.exception.TaskNotFoundException;
import com.ratana.task_management_api.task.exception.TaskStateConflictException;
import com.ratana.task_management_api.task.exception.UnauthorizedTaskAccessException;
import com.ratana.task_management_api.task.mapper.TaskMapper;
import com.ratana.task_management_api.task.repository.TaskRepository;
import com.ratana.task_management_api.task.service.TaskAuditService;
import com.ratana.task_management_api.task.service.TaskReviewerService;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class TaskReviewerServiceImpl implements TaskReviewerService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TaskAuditService taskAuditService;
    private final TaskMapper taskMapper;

    @Override
    public User resolveForNewTask(UUID reviewerId, User creator, Collection<UUID> workerIds) {
        if (reviewerId == null) {
            return null;
        }
        User reviewer = userRepository.findById(reviewerId)
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer not found"));
        if (!reviewer.isAccountEnabled()) {
            throw new BadRequestException("The reviewer's account is inactive.");
        }
        if (reviewer.getId().equals(creator.getId())) {
            throw new BadRequestException("You review the tasks you create already; pick someone else or no reviewer.");
        }
        if (workerIds.contains(reviewer.getId())) {
            throw new BadRequestException("The reviewer can't be one of the people doing the task.");
        }
        return reviewer;
    }

    @Override
    @Transactional
    public TaskResponse setReviewer(UUID taskId, UUID reviewerId, UserPrincipal actor) {
        Task task = taskRepository.findById(taskId).filter(Task::isActive)
                .orElseThrow(() -> new TaskNotFoundException(taskId));
        if (task.getCreator() == null || !task.getCreator().getId().equals(actor.getId())) {
            log.warn("Access denied: user {} tried to set the reviewer of task {} they didn't create", actor.getId(), taskId);
            throw new UnauthorizedTaskAccessException("Only the person who created this task can choose its reviewer.");
        }
        if (task.getStatus() != null && task.getStatus().isTerminal()) {
            throw new TaskStateConflictException(TaskStateConflictException.TASK_NOT_EDITABLE,
                    "A %s task cannot be changed. Reopen it first.".formatted(task.getStatus()));
        }
        User reviewer = resolveForNewTask(reviewerId, task.getCreator(), workersOf(task));
        UUID before = task.getReviewer() != null ? task.getReviewer().getId() : null;
        if (Objects.equals(before, reviewerId)) {
            return taskMapper.toResponse(task);
        }
        task.setReviewer(reviewer);
        // A group's work is submitted on its member tasks, so they get the same reviewer.
        if (task.isGroupTask()) {
            task.getSubtasks().forEach(member -> member.setReviewer(reviewer));
        }
        Task saved = taskRepository.save(task);
        taskAuditService.record(saved, actor.getId(), TaskAuditAction.TASK_UPDATED,
                TaskAuditService.values("reviewerId", before), TaskAuditService.values("reviewerId", reviewerId), null);
        log.info("Task {} reviewer {} -> {} by {}", taskId, before, reviewerId, actor.getId());
        return taskMapper.toResponse(saved);
    }

    /** Everyone doing the task: the assignee and collaborators, or a group's members. */
    private static Set<UUID> workersOf(Task task) {
        Set<UUID> ids = new LinkedHashSet<>();
        if (task.getAssignee() != null) {
            ids.add(task.getAssignee().getId());
        }
        task.getAssignments().stream().map(TaskAssignment::getUser).filter(Objects::nonNull)
                .forEach(user -> ids.add(user.getId()));
        if (task.isGroupTask()) {
            task.getSubtasks().stream().map(Task::getAssignee).filter(Objects::nonNull)
                    .forEach(user -> ids.add(user.getId()));
        }
        return ids;
    }
}
