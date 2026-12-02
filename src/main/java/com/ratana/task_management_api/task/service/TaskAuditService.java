package com.ratana.task_management_api.task.service;

import com.ratana.task_management_api.task.dto.response.TaskLogResponse;
import com.ratana.task_management_api.task.enums.TaskAuditAction;
import com.ratana.task_management_api.task.entity.Task;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Append-only task audit trail (task_logs). {@link #record} joins the caller's transaction on
 * purpose: the log row commits or rolls back together with the change it describes.
 */
public interface TaskAuditService {

    void record(Task task, UUID actorId, TaskAuditAction action, Map<String, Object> oldValue, Map<String, Object> newValue, String description);

    void record(Task task, UUID actorId, TaskAuditAction action, Map<String, Object> newValue);

    List<TaskLogResponse> history(UUID taskId, UserPrincipal actor);

    /** Ordered key/value map that, unlike {@code Map.of}, accepts null values (e.g. "no assignee"). */
    static Map<String, Object> values(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keysAndValues.length; i += 2) {
            map.put(String.valueOf(keysAndValues[i]), keysAndValues[i + 1]);
        }
        return map;
    }
}
