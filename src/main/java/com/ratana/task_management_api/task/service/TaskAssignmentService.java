package com.ratana.task_management_api.task.service;

import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.task.entity.TaskAssignment;
import com.ratana.task_management_api.user.entity.User;

import java.util.List;

public interface TaskAssignmentService {

    /**
     * Adds collaborators to the task's assignment list. Users already on the list, or the
     * primary assignee, are skipped. Callers load and authorize the users first; the
     * assignments are persisted through the Task cascade.
     */
    List<TaskAssignment> assignUsers(Task task, List<User> users, User assignedBy);
}
