package com.ratana.task_management_api.task.service.impl;

import com.ratana.task_management_api.task.service.TaskPermissionService;
import com.ratana.task_management_api.infrastructure.security.SecurityUtils;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class TaskPermissionServiceImpl implements TaskPermissionService {

    @Override
    public boolean hasPermission(UserPrincipal user, String permission) {
        if (user == null || permission == null || permission.isBlank()) {
            return false;
        }
        boolean allowed = user.hasPermission(permission);
        if (!allowed) {
            log.debug("Permission denied: user={} missing={}", user.getId(), permission);
        }
        return allowed;
    }

    @Override
    public boolean hasCurrentUserPermission(String permission) {
        return hasPermission(SecurityUtils.getCurrentUser(), permission);
    }

    @Override
    public boolean hasAnyPermission(UserPrincipal user, String... permissions) {
        if (user == null || permissions == null || permissions.length == 0) {
            return false;
        }
        return user.hasAnyPermission(permissions);
    }

    @Override
    public boolean hasAnyPermission(String... permissions) {
        try {
            return hasAnyPermission(SecurityUtils.getCurrentUser(), permissions);
        } catch (Exception e) {
            log.debug("Permission check failed, treating as denied: {}", e.getMessage());
            return false;
        }
    }
}
