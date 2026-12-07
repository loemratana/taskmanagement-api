package com.ratana.task_management_api.celebration.dto;

import com.ratana.task_management_api.celebration.enums.CelebrationGift;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record SendWishRequest(
        @NotBlank @Size(max = 64) String occasionKey,
        @NotNull UUID recipientId,
        @NotNull CelebrationGift gift,
        @Size(max = 300) String message
) {
}
