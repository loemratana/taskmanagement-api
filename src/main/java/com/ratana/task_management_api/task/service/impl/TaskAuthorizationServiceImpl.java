package com.ratana.task_management_api.task.service.impl;

import com.ratana.task_management_api.task.service.TaskAuthorizationService;
import com.ratana.task_management_api.task.service.TaskPermissionService;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.task.enums.ViewScope;
import com.ratana.task_management_api.task.exception.UnauthorizedTaskAccessException;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.task.workflow.TaskPermissions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@Slf4j
@RequiredArgsConstructor
public class TaskAuthorizationServiceImpl implements TaskAuthorizationService {

    private final TaskPermissionService permissionService;

    @Override
    public boolean canCreateTask(UserPrincipal actor) {
        return permissionService.hasPermission(actor, TaskPermissions.TASK_CREATE);
    }

    @Override
    public void assertCanCreate(UserPrincipal actor) {
        if (!canCreateTask(actor)) {
            log.warn("Access denied: user {} may not create tasks", actor.getId());
            throw new UnauthorizedTaskAccessException("Not authorized to create tasks.");
        }
    }

    @Override
    public boolean canAssignTask(UserPrincipal actor, Task task, User targetUser) {
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_ALL)) {
            return true;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_DEPARTMENT)) {
            return sameDepartment(actor, task) && sameDepartment(actor, targetUser);
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_TEAM)) {
            return isTeamTask(actor, task) && isDirectReport(actor, targetUser);
        }
        return false;
    }

    @Override
    public void assertCanAssign(UserPrincipal actor, Task task, User targetUser) {
        if (!canAssignTask(actor, task, targetUser)) {
            log.warn("Access denied: user {} may not assign task {} to user {}",
                    actor.getId(), task.getId(), targetUser.getId());
            throw new UnauthorizedTaskAccessException("You do not have permission to assign this task.");
        }
    }

    @Override
    public boolean canViewTask(UserPrincipal actor, Task task) {
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_VIEW_ALL)
                || permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_ALL)) {
            return true;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_VIEW_DEPARTMENT)
                && sameDepartment(actor, task)) {
            return true;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_VIEW_TEAM)
                && isTeamTask(actor, task)) {
            return true;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_VIEW_ASSIGNED)
                && isAssignee(actor, task)) {
            return true;
        }
        return isCreator(actor, task) || isAssignee(actor, task);
    }

    @Override
    public void assertCanView(UserPrincipal actor, Task task) {
        if (!canViewTask(actor, task)) {
            log.warn("Access denied: user {} may not view task {}", actor.getId(), task.getId());
            throw new UnauthorizedTaskAccessException("You do not have permission to view this task.");
        }
    }

    @Override
    public boolean canUpdateTask(UserPrincipal actor, Task task) {
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_ALL)) {
            return true;
        }
        // tasks:update means "update any task you can see", not any task at all.
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_UPDATE) && canViewTask(actor, task)) {
            return true;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_DEPARTMENT)
                && sameDepartment(actor, task)) {
            return true;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_TEAM)
                && isTeamTask(actor, task)) {
            return true;
        }
        return permissionService.hasPermission(actor, TaskPermissions.TASK_UPDATE_OWN)
                && isAssignee(actor, task);
    }

    @Override
    public void assertCanUpdate(UserPrincipal actor, Task task) {
        if (!canUpdateTask(actor, task)) {
            log.warn("Access denied: user {} may not update task {}", actor.getId(), task.getId());
            throw new UnauthorizedTaskAccessException("You do not have permission to update this task.");
        }
    }

    @Override
    public boolean canTransition(UserPrincipal actor, Task task, TaskStatus target) {
        if (target == TaskStatus.CANCELLED) {
            return canCancel(actor, task);
        }
        if (task.getStatus().isTerminal() && target == TaskStatus.TODO) {
            return permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_REOPEN_ALL);
        }
        if (target == TaskStatus.APPROVED || target == TaskStatus.REJECTED) {
            return canReview(actor, task);
        }
        if (target == TaskStatus.DONE) {
            return canClose(actor, task);
        }
        if (target == TaskStatus.IN_PROGRESS || target == TaskStatus.IN_REVIEW || target == TaskStatus.BLOCKED) {
            return permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_ADVANCE_ALL)
                    || (permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_ADVANCE_OWN)
                            && isAssignee(actor, task));
        }
        return false;
    }

    @Override
    public boolean canReview(UserPrincipal actor, Task task) {
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_REVIEW_ALL)
                || permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_ALL)) {
            return true;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_REVIEW_DEPARTMENT)
                && sameDepartment(actor, task)) {
            return true;
        }
        return permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_REVIEW_TEAM)
                && isDirectReportTask(actor, task);
    }

    @Override
    public boolean canReviewAll(UserPrincipal actor) {
        return permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_REVIEW_ALL)
                || permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_ALL);
    }

    @Override
    public boolean canReviewDepartment(UserPrincipal actor) {
        return actor.getDepartmentId() != null
                && permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_REVIEW_DEPARTMENT);
    }

    @Override
    public boolean canReviewTeam(UserPrincipal actor) {
        return permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_REVIEW_TEAM);
    }

    @Override
    public boolean canArchive(UserPrincipal actor, Task task) {
        return permissionService.hasPermission(actor, TaskPermissions.TASK_DELETE) && canViewTask(actor, task);
    }

    @Override
    public void assertCanArchive(UserPrincipal actor, Task task) {
        if (!canArchive(actor, task)) {
            log.warn("Access denied: user {} may not archive task {}", actor.getId(), task.getId());
            throw new UnauthorizedTaskAccessException("You do not have permission to delete this task.");
        }
    }

    @Override
    public boolean canClose(UserPrincipal actor, Task task) {
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_CLOSE_ALL)) {
            return true;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_CLOSE_DEPARTMENT)
                && sameDepartment(actor, task)) {
            return true;
        }
        return permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_CLOSE_TEAM)
                && isTeamTask(actor, task);
    }

    @Override
    public boolean canCancel(UserPrincipal actor, Task task) {
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_CANCEL_ALL)) {
            return true;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_CANCEL_DEPARTMENT)
                && sameDepartment(actor, task)) {
            return true;
        }
        // No fallback to update rights: an assignee with tasks:update:own must not be able to cancel (Q-10).
        return permissionService.hasPermission(actor, TaskPermissions.TASK_TRANSITION_CANCEL_TEAM)
                && isTeamTask(actor, task);
    }

    @Override
    public boolean canEditPlanningFields(UserPrincipal actor, Task task) {
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_ALL)) {
            return true;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_UPDATE) && canViewTask(actor, task)) {
            return true;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_DEPARTMENT)
                && sameDepartment(actor, task)) {
            return true;
        }
        return permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_TEAM)
                && isTeamTask(actor, task);
    }

    @Override
    public ViewScope resolveViewScope(UserPrincipal actor) {
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_VIEW_ALL)
                || permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_ALL)) {
            log.debug("View scope for user {}: ALL", actor.getId());
            return ViewScope.ALL;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_VIEW_DEPARTMENT)
                || permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_DEPARTMENT)) {
            log.debug("View scope for user {}: DEPARTMENT", actor.getId());
            return ViewScope.DEPARTMENT;
        }
        if (permissionService.hasPermission(actor, TaskPermissions.TASK_VIEW_TEAM)
                || permissionService.hasPermission(actor, TaskPermissions.TASK_ASSIGN_TEAM)) {
            log.debug("View scope for user {}: TEAM", actor.getId());
            return ViewScope.TEAM;
        }
        log.debug("View scope for user {}: OWN", actor.getId());
        return ViewScope.OWN;
    }

    @Override
    public boolean isAssignee(UserPrincipal actor, Task task) {
        return task.isAssignee(actor.getId());
    }

    private boolean isCreator(UserPrincipal actor, Task task) {
        return task.getCreator() != null && Objects.equals(task.getCreator().getId(), actor.getId());
    }

    /** Created by the actor, assigned to the actor, or assigned to one of the actor's direct reports. */
    private boolean isTeamTask(UserPrincipal actor, Task task) {
        return isCreator(actor, task)
                || (task.getAssignee() != null && Objects.equals(task.getAssignee().getId(), actor.getId()))
                || isDirectReportTask(actor, task);
    }

    private boolean isDirectReportTask(UserPrincipal actor, Task task) {
        return task.getAssignee() != null && isDirectReport(actor, task.getAssignee());
    }

    private boolean isDirectReport(UserPrincipal actor, User user) {
        return user.getManager() != null && Objects.equals(user.getManager().getId(), actor.getId());
    }

    private boolean sameDepartment(UserPrincipal actor, Task task) {
        return actor.getDepartmentId() != null
                && task.getDepartment() != null
                && Objects.equals(actor.getDepartmentId(), task.getDepartment().getId());
    }

    private boolean sameDepartment(UserPrincipal actor, User target) {
        return actor.getDepartmentId() != null
                && target.getDepartment() != null
                && Objects.equals(actor.getDepartmentId(), target.getDepartment().getId());
    }
}
