package com.ratana.task_management_api.task.service;

import com.ratana.task_management_api.task.entity.Task;

import java.util.List;
import java.util.UUID;

/**
 * Keeps a group task's status in step with its member subtasks. A group task has no assignee and
 * nobody submits on it; its status is derived:
 * <ul>
 *   <li>every member approved/done → DONE (auto-close)</li>
 *   <li>every member still TODO → TODO</li>
 *   <li>otherwise → IN_PROGRESS</li>
 *   <li>every member cancelled → CANCELLED</li>
 * </ul>
 * Archived members are ignored, cancelled ones don't block closing. A member reopened after the
 * group closed reopens the group. Progress needs no syncing: Task#computeProgress averages members.
 */
public interface TaskGroupService {

    /** Call after any status/active change of {@code member}; a no-op unless its parent is a group task. */
    void onMemberChanged(Task member, UUID actorId);

    void sync(Task group, UUID actorId);

    /** Editing a group task edits the brief every unfinished member is working from; returns those members. */
    List<Task> copyBriefToMembers(Task group);
}
