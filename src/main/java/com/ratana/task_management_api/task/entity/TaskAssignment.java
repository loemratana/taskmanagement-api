package com.ratana.task_management_api.task.entity;

import com.ratana.task_management_api.user.entity.User;


import com.ratana.task_management_api.task.enums.AssignmentStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
import java.util.UUID;

@Entity
@Table(
        name="task_assignments",
        uniqueConstraints={
                @UniqueConstraint(
                        columnNames={
                                "task_id",
                                "user_id"
                        }
                )
        })
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;



    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name="task_id",
            nullable=false
    )
    private Task task;

    // employee
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name="user_id",
            nullable=false
    )
    private User user;

    // manager/supervisor
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name="assigned_by_id"
    )
    private User assignedBy;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private AssignmentStatus status =
            AssignmentStatus.ASSIGNED;

    private Instant assignedAt;

    private Instant completedAt;
}
