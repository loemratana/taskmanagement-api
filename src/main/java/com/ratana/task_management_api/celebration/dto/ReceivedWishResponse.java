package com.ratana.task_management_api.celebration.dto;

import com.ratana.task_management_api.celebration.enums.CelebrationOccasion;
import lombok.Builder;

/** A wish someone sent you, with the celebration it was for. Stays readable after the celebration ends. */
@Builder
public record ReceivedWishResponse(
        CelebrationOccasion occasion,
        /* Groups wishes of the same celebration: "BIRTHDAY-2026" or "AWARD-<award id>". */
        String occasionKey,
        /* "Birthday 2026" for a birthday; the award period, e.g. "November 2026", for a top place. */
        String occasionLabel,
        /* Your place (1-3) for TOP_PERFORMER; null for a birthday, or when the award is gone. */
        Integer rank,
        CelebrationWishResponse wish
) {
}
