package com.ratana.task_management_api.user.exception;

import com.ratana.task_management_api.common.exception.DuplicateResourceException;

/** The email already belongs to another user. 409 DUPLICATE_RESOURCE. */
public class DuplicateEmailException extends DuplicateResourceException {
    public DuplicateEmailException(String message) {
        super(message);
    }
}
