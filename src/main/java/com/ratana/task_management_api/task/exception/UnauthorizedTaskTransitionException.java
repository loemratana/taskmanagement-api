package com.ratana.task_management_api.task.exception;

/** The caller may see the task but not move it to the requested status. 403 TASK_TRANSITION_FORBIDDEN. */
public class UnauthorizedTaskTransitionException extends UnauthorizedTaskAccessException {
    public UnauthorizedTaskTransitionException(String message) {
        super(message);
    }
}
