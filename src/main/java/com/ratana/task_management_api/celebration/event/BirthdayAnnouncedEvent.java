package com.ratana.task_management_api.celebration.event;

import java.util.List;
import java.util.UUID;

/**
 * Published when a birthday is marked as announced; the people are notified after the commit.
 *
 * @param celebrantIds who sees the birthday in the app (the person excluded)
 */
public record BirthdayAnnouncedEvent(UUID personId, String fullName, List<UUID> celebrantIds) {
}
