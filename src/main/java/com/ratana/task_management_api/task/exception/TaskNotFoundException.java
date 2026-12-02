package com.ratana.task_management_api.task.exception;

import com.ratana.task_management_api.common.exception.ResourceNotFoundException;

import java.util.UUID;

/** No such task, or it is archived. 404 RESOURCE_NOT_FOUND, like every {@link ResourceNotFoundException}. */
public class TaskNotFoundException extends ResourceNotFoundException {

    public TaskNotFoundException(UUID taskId) {
        super("Task not found: " + taskId);
    }
}
