package com.ratana.task_management_api.task.service;

import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.task.dto.response.TaskResponse;
import com.ratana.task_management_api.user.entity.User;

import java.util.Collection;
import java.util.UUID;

/**
 * The optional per-task reviewer: someone the creator names to review submitted work besides
 * themselves. Work is always reported to the creator; this only adds one more person who may approve.
 */
public interface TaskReviewerService {

    /**
     * The reviewer for a new task, or null when none was asked for. Must be active, not the creator
     * (who reviews anyway) and not one of the people doing the work.
     */
    User resolveForNewTask(UUID reviewerId, User creator, Collection<UUID> workerIds);

    /** Sets or clears ({@code reviewerId} null) the reviewer; only the task's creator may. */
    TaskResponse setReviewer(UUID taskId, UUID reviewerId, UserPrincipal actor);
}
