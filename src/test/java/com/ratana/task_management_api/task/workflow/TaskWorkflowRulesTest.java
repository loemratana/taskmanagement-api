package com.ratana.task_management_api.task.workflow;

import com.ratana.task_management_api.task.service.impl.TaskAuthorizationServiceImpl;
import com.ratana.task_management_api.task.service.impl.TaskPermissionServiceImpl;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.task.exception.InvalidTaskTransitionException;
import com.ratana.task_management_api.task.exception.UnauthorizedTaskTransitionException;
import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.user.enums.UserStatus;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.task.service.TaskAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real authorization + workflow classes against the seeded role grants (MIG/V7, V10). */
class TaskWorkflowRulesTest {

    private TaskAuthorizationService authorization;
    private TaskWorkflowService workflow;

    private final UUID departmentId = UUID.randomUUID();
    private UserPrincipal admin;
    private UserPrincipal manager;
    private UserPrincipal employee;
    private Task task;

    private UserPrincipal principal(String... authorities) {
        return new UserPrincipal(UUID.randomUUID(), "x@example.com", "hash", departmentId,
                Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList(), true);
    }

    @BeforeEach
    void setUp() {
        authorization = new TaskAuthorizationServiceImpl(new TaskPermissionServiceImpl());
        workflow = new TaskWorkflowService(new TaskStatusTransitionPolicy(authorization));

        admin = principal("ROLE_ADMIN", "tasks:assign:all", "tasks:update", "tasks:view:all",
                "tasks:transition:close:all", "tasks:transition:cancel:all",
                "tasks:transition:reopen:all", "tasks:transition:advance:own", "tasks:transition:advance:all");
        manager = principal("ROLE_MANAGER", "tasks:create", "tasks:update", "tasks:view:team", "tasks:assign:team",
                "tasks:transition:advance:own", "tasks:transition:close:team",
                "tasks:transition:cancel:team");
        employee = principal("ROLE_EMPLOYEE", "tasks:read", "tasks:view:assigned", "tasks:update:own",
                "tasks:transition:advance:own");

        User managerUser = new User();
        managerUser.setId(manager.getId());
        User employeeUser = new User();
        employeeUser.setId(employee.getId());
        employeeUser.setManager(managerUser);
        Department department = new Department();
        department.setId(departmentId);

        task = Task.builder().id(UUID.randomUUID()).status(TaskStatus.TODO)
                .department(department).creator(managerUser).assignee(employeeUser).build();
    }

    @Test
    @DisplayName("TC-WF-09: an assignee with only update:own cannot cancel (DEF-09)")
    void employee_cannotCancelOwnTask() {
        assertThat(authorization.canUpdateTask(employee, task)).isTrue();
        assertThat(authorization.canCancel(employee, task)).isFalse();
        assertThatThrownBy(() -> workflow.assertCanChangeStatus(task, TaskStatus.CANCELLED, employee))
                .isInstanceOf(UnauthorizedTaskTransitionException.class);
        assertThat(authorization.canCancel(manager, task)).isTrue();
    }

    @Test
    @DisplayName("TC-WF-12: admins follow the status graph (DEF-08)")
    void admin_cannotLeaveGraph() {
        task.setStatus(TaskStatus.DONE);
        assertThatThrownBy(() -> workflow.assertCanChangeStatus(task, TaskStatus.IN_PROGRESS, admin))
                .isInstanceOf(InvalidTaskTransitionException.class);
        task.setStatus(TaskStatus.TODO);
        assertThatThrownBy(() -> workflow.assertCanChangeStatus(task, TaskStatus.DONE, admin))
                .isInstanceOf(InvalidTaskTransitionException.class);
    }

    @Test
    @DisplayName("TC-WF-13: reopen DONE/CANCELLED → TODO needs tasks:transition:reopen:all (Q-07)")
    void reopen_requiresReopenPermission() {
        task.setStatus(TaskStatus.DONE);
        assertThatCode(() -> workflow.assertCanChangeStatus(task, TaskStatus.TODO, admin)).doesNotThrowAnyException();
        assertThatThrownBy(() -> workflow.assertCanChangeStatus(task, TaskStatus.TODO, manager))
                .isInstanceOf(UnauthorizedTaskTransitionException.class);

        task.setStatus(TaskStatus.CANCELLED);
        assertThatCode(() -> workflow.assertCanChangeStatus(task, TaskStatus.TODO, admin)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Assignee can block an in-progress task and resume it; blocked work can't skip to review")
    void blocked_assigneeBlocksAndResumes() {
        task.setStatus(TaskStatus.IN_PROGRESS);
        assertThatCode(() -> workflow.assertCanChangeStatus(task, TaskStatus.BLOCKED, employee))
                .doesNotThrowAnyException();

        task.setStatus(TaskStatus.BLOCKED);
        assertThatCode(() -> workflow.assertCanChangeStatus(task, TaskStatus.IN_PROGRESS, employee))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> workflow.assertCanChangeStatus(task, TaskStatus.IN_REVIEW, employee))
                .isInstanceOf(InvalidTaskTransitionException.class);
        assertThatThrownBy(() -> workflow.assertCanChangeStatus(task, TaskStatus.CANCELLED, employee))
                .isInstanceOf(UnauthorizedTaskTransitionException.class);
        assertThatCode(() -> workflow.assertCanChangeStatus(task, TaskStatus.CANCELLED, manager))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Only the assignee can mark a task blocked, and only from IN_PROGRESS")
    void blocked_onlyAssigneeFromInProgress() {
        task.setStatus(TaskStatus.IN_PROGRESS);
        assertThatThrownBy(() -> workflow.assertCanChangeStatus(task, TaskStatus.BLOCKED, manager))
                .isInstanceOf(UnauthorizedTaskTransitionException.class);

        task.setStatus(TaskStatus.TODO);
        assertThatThrownBy(() -> workflow.assertCanChangeStatus(task, TaskStatus.BLOCKED, employee))
                .isInstanceOf(InvalidTaskTransitionException.class);
    }

    @Test
    @DisplayName("tasks:transition:advance:all lets an admin advance a task they are not assigned to")
    void advanceAll_adminAdvancesUnassignedTask() {
        task.setStatus(TaskStatus.TODO);
        assertThatCode(() -> workflow.assertCanChangeStatus(task, TaskStatus.IN_PROGRESS, admin))
                .doesNotThrowAnyException();
        task.setStatus(TaskStatus.IN_PROGRESS);
        assertThatCode(() -> workflow.assertCanChangeStatus(task, TaskStatus.BLOCKED, admin))
                .doesNotThrowAnyException();
        assertThatCode(() -> workflow.assertCanChangeStatus(task, TaskStatus.IN_REVIEW, admin))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("TC-TASK-10: only the task's manager may change planning fields (Q-09)")
    void planningFields_managerYesAssigneeNo() {
        assertThat(authorization.canEditPlanningFields(manager, task)).isTrue();
        assertThat(authorization.canEditPlanningFields(admin, task)).isTrue();
        assertThat(authorization.canEditPlanningFields(employee, task)).isFalse();
    }

    @Test
    @DisplayName("Submitted work goes to the creator: only they may approve, not the assignee's manager or an admin")
    void review_onlyByCreator() {
        UserPrincipal creator = principal("ROLE_MANAGER", "tasks:create");
        User creatorUser = new User();
        creatorUser.setId(creator.getId());
        task.setCreator(creatorUser);   // a manager from elsewhere created it; the employee's own manager did not
        task.setStatus(TaskStatus.IN_REVIEW);

        assertThat(authorization.canReview(creator, task)).isTrue();
        assertThat(authorization.canReview(manager, task)).isFalse();
        assertThat(authorization.canReview(admin, task)).isFalse();
        assertThat(authorization.canReview(employee, task)).isFalse();
        assertThatCode(() -> workflow.assertCanChangeStatus(task, TaskStatus.APPROVED, creator)).doesNotThrowAnyException();
        assertThatThrownBy(() -> workflow.assertCanChangeStatus(task, TaskStatus.APPROVED, manager))
                .isInstanceOf(UnauthorizedTaskTransitionException.class);

        task.setStatus(TaskStatus.APPROVED);   // and whoever approves can close it, without close permissions
        assertThat(authorization.canClose(creator, task)).isTrue();
    }

    @Test
    @DisplayName("The reviewer the creator named may approve and see the task, even from another department")
    void review_byNamedReviewer() {
        UserPrincipal reviewer = new UserPrincipal(UUID.randomUUID(), "r@example.com", "hash", UUID.randomUUID(),
                List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")), true);
        User reviewerUser = new User();
        reviewerUser.setId(reviewer.getId());
        task.setReviewer(reviewerUser);
        task.setStatus(TaskStatus.IN_REVIEW);

        assertThat(authorization.canViewTask(reviewer, task)).isTrue();
        assertThat(authorization.canReview(reviewer, task)).isTrue();
        assertThat(authorization.canReview(manager, task)).isTrue();   // still the creator in this setup
    }

    @Test
    @DisplayName("Creator gone and no active reviewer: the department manager reviews instead")
    void review_fallsBackToDepartmentManager_whenCreatorInactive() {
        UserPrincipal departmentManager = principal("ROLE_MANAGER");
        User departmentManagerUser = new User();
        departmentManagerUser.setId(departmentManager.getId());
        task.getDepartment().setManager(departmentManagerUser);
        task.setStatus(TaskStatus.IN_REVIEW);

        // While the creator is active, the department manager has no say.
        assertThat(authorization.canReview(departmentManager, task)).isFalse();

        task.getCreator().setStatus(UserStatus.INACTIVE);
        assertThat(task.reportsTo()).extracting(User::getId).containsExactly(departmentManager.getId());
        assertThat(authorization.canReview(departmentManager, task)).isTrue();
        assertThat(authorization.canViewTask(departmentManager, task)).isTrue();
        assertThat(authorization.canReview(manager, task)).isFalse();   // the deactivated creator

        // An active named reviewer still takes precedence over the fallback.
        User reviewerUser = new User();
        reviewerUser.setId(UUID.randomUUID());
        task.setReviewer(reviewerUser);
        assertThat(task.reportsTo()).extracting(User::getId).containsExactly(reviewerUser.getId());
        assertThat(authorization.canReview(departmentManager, task)).isFalse();
    }

    @Test
    @DisplayName("No active creator, reviewer or department manager: nobody reviews (admins use the override)")
    void review_nobody_whenDepartmentHasNoActiveManager() {
        task.getCreator().setActive(false);
        assertThat(task.reportsTo()).isEmpty();

        User inactiveManager = new User();
        inactiveManager.setId(UUID.randomUUID());
        inactiveManager.setStatus(UserStatus.SUSPENDED);
        task.getDepartment().setManager(inactiveManager);
        assertThat(task.reportsTo()).isEmpty();
    }
}
