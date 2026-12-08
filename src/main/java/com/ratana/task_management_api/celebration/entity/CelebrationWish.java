package com.ratana.task_management_api.celebration.entity;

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

/** One teammate's wish (a message, with an optional emoji or sticker) for someone's birthday or top-performer place. */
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

    @Column(nullable = false, length = 300)
    private String message;

    /** One emoji picked in the app; null for none. */
    @Column(length = 32)
    private String reaction;

    /** Key of an animated sticker bundled in the app, e.g. "confetti-burst"; null for none. */
    @Column(length = 40)
    private String sticker;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
