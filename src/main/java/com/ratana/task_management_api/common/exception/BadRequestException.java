package com.ratana.task_management_api.common.exception;

/**
 * The request is understood but breaks a business rule (400 BAD_REQUEST), e.g. "a user cannot be
 * their own manager". Use this for any 400 the service layer raises; field format errors come from
 * bean validation instead.
 *
 * <p>Which exception to throw:
 * <ul>
 *   <li>400 — {@code BadRequestException}</li>
 *   <li>403 — Spring's {@code AccessDeniedException}; for tasks, {@code UnauthorizedTaskAccessException}</li>
 *   <li>404 — {@link ResourceNotFoundException} (or a subclass such as {@code TaskNotFoundException})</li>
 *   <li>409 — {@link DuplicateResourceException}; for task state, {@code TaskStateConflictException} with an error code</li>
 * </ul>
 */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
