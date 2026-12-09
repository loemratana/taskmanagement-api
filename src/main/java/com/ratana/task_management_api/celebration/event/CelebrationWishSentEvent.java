package com.ratana.task_management_api.celebration.event;

import java.util.UUID;

/** Published when a wish is saved; the recipient is notified after the commit. */
public record CelebrationWishSentEvent(UUID wishId, UUID recipientId, UUID senderId, String title, String message) {
}
