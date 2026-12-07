package com.ratana.task_management_api.celebration.dto;

import com.ratana.task_management_api.celebration.enums.CelebrationGift;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record CelebrationWishResponse(
        UUID id,
        UUID senderId,
        String senderName,
        String senderAvatarUrl,
        CelebrationGift gift,
        String message,
        Instant createdAt
) {
}
