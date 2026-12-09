package com.ratana.task_management_api.task.reminder;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TaskReminderSettingRepository extends JpaRepository<TaskReminderSetting, UUID> {

    @EntityGraph(attributePaths = {"schedules"})
    Optional<TaskReminderSetting> findByTaskId(UUID taskId);

    /** Settings (with schedules) for many tasks in one query: the scheduler's per-tick lookup. */
    @EntityGraph(attributePaths = {"schedules"})
    List<TaskReminderSetting> findByTaskIdIn(Collection<UUID> taskIds);
}
