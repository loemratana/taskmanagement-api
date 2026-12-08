package com.ratana.task_management_api.celebration.dto;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record CelebrationWishResponse(
        UUID id,
        UUID senderId,
        String senderName,
        String senderAvatarUrl,
        String message,
        /* An emoji, or null. */
        String reaction,
        /* An app sticker key, or null. */
        String sticker,
        Instant createdAt
) {
}
