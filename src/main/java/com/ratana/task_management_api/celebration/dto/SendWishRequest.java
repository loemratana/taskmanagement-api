package com.ratana.task_management_api.celebration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * A wish is a message, optionally with a visual. The app owns how they look: the server stores them as given.
 *
 * @param reaction one emoji (or emoji sequence) picked in the app, e.g. "🎉"; no letters or spaces
 * @param sticker  the key of an animated sticker bundled in the app, e.g. "confetti-burst"
 */
public record SendWishRequest(
        @NotBlank @Size(max = 64) String occasionKey,
        @NotNull UUID recipientId,
        @NotBlank @Size(max = 300) String message,
        @Size(max = 32) @Pattern(regexp = "^[^\\s\\p{L}]+$", message = "must be an emoji") String reaction,
        @Size(max = 40) @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$", message = "must be a sticker key like confetti-burst")
        String sticker
) {
}
