package com.ratana.task_management_api.task.exception;

/** The requested status change is not an edge of the workflow graph. 400 INVALID_STATUS_TRANSITION. */
public class InvalidTaskTransitionException extends RuntimeException {
    public InvalidTaskTransitionException(String message) {
        super(message);
    }
}
