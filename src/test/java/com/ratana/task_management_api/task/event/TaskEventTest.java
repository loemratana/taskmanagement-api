package com.ratana.task_management_api.task.event;

import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.user.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TaskEventTest {

    private static User user() {
        User user = new User();
        user.setId(UUID.randomUUID());
        return user;
    }

    private static Task task(User creator, User reviewer, User departmentManager) {
        Department department = new Department();
        department.setId(UUID.randomUUID());
        department.setManager(departmentManager);
        return Task.builder().id(UUID.randomUUID()).title("Report").status(TaskStatus.IN_PROGRESS)
                .creator(creator).reviewer(reviewer).assignee(user()).department(department).build();
    }

    @Test
    @DisplayName("A submission is reported to the creator and the reviewer they named")
    void submitted_reportsToCreatorAndReviewer() {
        User creator = user();
        User reviewer = user();

        TaskEvent event = TaskEvent.submitted(task(creator, reviewer, user()), UUID.randomUUID(), "Dara",
                "IN_PROGRESS", UUID.randomUUID(), null);

        assertThat(event.reportsToIds()).containsExactly(creator.getId(), reviewer.getId());
    }

    @Test
    @DisplayName("The creator left and named no reviewer: the department manager is told instead")
    void submitted_fallsBackToDepartmentManager() {
        User creator = user();
        creator.setActive(false);
        User departmentManager = user();

        TaskEvent event = TaskEvent.submitted(task(creator, null, departmentManager), UUID.randomUUID(), "Dara",
                "IN_PROGRESS", UUID.randomUUID(), null);

        assertThat(event.reportsToIds()).containsExactly(departmentManager.getId());
    }
}
