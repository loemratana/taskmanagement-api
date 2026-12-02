package com.ratana.task_management_api.task.reminder;

import com.ratana.task_management_api.common.entity.BaseEntity;
import com.ratana.task_management_api.task.entity.Task;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One row per (task, schedule slot, calendar date) that the scheduler has decided on.
 * The unique constraint is the actual duplicate-prevention mechanism — safe even across
 * concurrent scheduler runs or multiple app instances.
 */
@Entity
@Table(
        name = "task_reminder_logs",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"task_id", "task_reminder_schedule_id", "reminder_date"})
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaskReminderLog extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "task_reminder_schedule_id", nullable = false)
    private TaskReminderSchedule schedule;

    @Column(name = "reminder_date", nullable = false)
    private LocalDate reminderDate;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReminderLogStatus status;

    @Column(name = "notification_id")
    private UUID notificationId;
}
