package com.ratana.task_management_api.task.mapper;


import com.ratana.task_management_api.task.dto.request.CreateTaskRequest;
import com.ratana.task_management_api.task.dto.response.TaskResponse;
import com.ratana.task_management_api.task.enums.Priority;
import com.ratana.task_management_api.task.enums.TaskStatus;
import com.ratana.task_management_api.organization.entity.Department;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.user.entity.User;
import com.ratana.task_management_api.common.time.BusinessClock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class TaskMapper {

    private final BusinessClock businessClock;

    /**
     * Past its due date (business timezone) and not finished. For a submittable task this is exactly
     * when submitting requires a late reason.
     */
    private boolean isOverdue(Task task) {
        return task.isOverdueOn(businessClock.today());
    }

    public Task toEntity(CreateTaskRequest createTaskRequest) {
        return Task.builder()
                .title(createTaskRequest.getTitle())

                .description(createTaskRequest.getDescription())

                .status(
                        createTaskRequest.getStatus() != null
                                ? createTaskRequest.getStatus()
                                : TaskStatus.TODO
                )

                .priority(
                        createTaskRequest.getPriority() != null
                                ? createTaskRequest.getPriority()
                                : Priority.MEDIUM
                )

                .startDate(createTaskRequest.getStartDate())

                .dueDate(createTaskRequest.getDueDate())

                .build();
    }

    public TaskResponse toResponse(Task task) {
        if (task == null) {
            return null;
        }
        return TaskResponse.builder()

                .id(task.getId())
                .title(task.getTitle())
                .description(task.getDescription())
                .status(task.getStatus())
                .priority(task.getPriority())
                .creator(
                        mapUser(task.getCreator())
                )
                .assignedBy(
                        mapUser(task.getAssignedBy())
                )
                .reviewer(mapUser(task.getReviewer()))
                .reportsTo(task.reportsTo().stream().map(this::mapUser).toList())
                .assignee(
                        mapUser(task.getAssignee())
                )
                .assignees(mapAssignees(task))
                .department(
                        TaskResponse.DepartmentRef.builder()
                                .id(task.getDepartment().getId())
                                .name(task.getDepartment().getName())
                                .build()
                )
                // getParentTask().getId() reads the id off the lazy proxy without loading the parent.
                .parentTaskId(task.getParentTask() != null ? task.getParentTask().getId() : null)
                .groupTask(task.isGroupTask())
                .memberCount(task.isGroupTask() ? task.countableSubtasks().size() : null)
                .completedMemberCount(task.isGroupTask()
                        ? (int) task.countableSubtasks().stream()
                                .filter(subtask -> TaskStatus.COMPLETED.contains(subtask.getStatus())).count()
                        : null)
                .startDate(task.getStartDate() != null ? task.getStartDate().atStartOfDay() : null)
                .dueDate(task.getDueDate())
                .overdue(isOverdue(task))
                .completedAt(businessClock.dateOf(task.getCompletedAt()))
                .progress(task.computeProgress())
                .createdAt(task.getCreatedAt())

                .updatedAt(task.getUpdatedAt())

                .build();
    }

    /**
     * Primary assignee first, then additional collaborators, deduplicated by user id.
     * Must run inside a transaction — it reads the lazy {@code assignments} collection.
     */
    private List<TaskResponse.UserRef> mapAssignees(Task task) {
        Map<UUID, TaskResponse.UserRef> byId = new LinkedHashMap<>();
        if (task.getAssignee() != null) {
            byId.put(task.getAssignee().getId(), mapUser(task.getAssignee()));
        }
        if (task.getAssignments() != null) {
            for (var assignment : task.getAssignments()) {
                User user = assignment.getUser();
                if (user != null) {
                    byId.putIfAbsent(user.getId(), mapUser(user));
                }
            }
        }
        return new ArrayList<>(byId.values());
    }

    public TaskResponse.UserRef mapUser(User user) {
        if (user == null) {
            return null;
        }
        return TaskResponse.UserRef.builder()
                .id(user.getId())

                .name(user.getFullName())

                .email(user.getEmail())

                .avatarUrl(user.getAvatarUrl())

                .build();


    }

    private TaskResponse.DepartmentRef mapDepartment(Department department
    ) {
        if (department == null) {
            return null;
        }
        return TaskResponse.DepartmentRef.builder()

                .id(department.getId())

                .name(department.getName())

                .build();
    }

    public List<TaskResponse> toListResponse(List<Task> taskList) {
        if (taskList == null) {
            return null;
        }

        return taskList.stream().map(this::toResponse).toList();
    }
}
