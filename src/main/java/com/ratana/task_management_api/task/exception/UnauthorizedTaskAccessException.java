package com.ratana.task_management_api.task.exception;

/** The caller may not view, change or assign this task. 403 TASK_ACCESS_DENIED. */
public class UnauthorizedTaskAccessException extends RuntimeException {
    public UnauthorizedTaskAccessException(String message) {
        super(message);
    }
}
