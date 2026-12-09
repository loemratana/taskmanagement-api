package com.ratana.task_management_api.task.service;

import com.ratana.task_management_api.infrastructure.security.UserPrincipal;

/**
 * Thin permission checker over JWT authorities.
 * Resource-scoped rules (department, assignee) belong in {@link TaskAuthorizationService}.
 */
public interface TaskPermissionService {

    boolean hasPermission(UserPrincipal user, String permission);

    boolean hasCurrentUserPermission(String permission);

    boolean hasAnyPermission(UserPrincipal user, String... permissions);

    boolean hasAnyPermission(String... permissions);
}
