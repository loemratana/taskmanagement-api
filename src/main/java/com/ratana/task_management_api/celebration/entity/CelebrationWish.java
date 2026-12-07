package com.ratana.task_management_api.celebration.entity;

import com.ratana.task_management_api.celebration.enums.CelebrationGift;
import com.ratana.task_management_api.celebration.enums.CelebrationOccasion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** One teammate's wish (and gift) for someone's birthday or top-performer place. */
@Entity
@Table(name = "celebration_wishes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CelebrationWish {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CelebrationOccasion occasion;

    /** "BIRTHDAY-2026" or "AWARD-<award id>". */
    @Column(name = "occasion_key", nullable = false, length = 64)
    private String occasionKey;

    @Column(name = "recipient_id", nullable = false)
    private UUID recipientId;

    @Column(name = "sender_id", nullable = false)
    private UUID senderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CelebrationGift gift;

    @Column(length = 300)
    private String message;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
