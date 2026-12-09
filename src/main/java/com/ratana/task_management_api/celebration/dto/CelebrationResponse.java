package com.ratana.task_management_api.celebration.dto;

import com.ratana.task_management_api.celebration.enums.CelebrationOccasion;
import lombok.Builder;

import java.util.List;
import java.util.UUID;

/** One thing to celebrate today: a teammate's (or your own) birthday, or a recent top-3 place. */
@Builder
public record CelebrationResponse(
        CelebrationOccasion occasion,
        /* Send this back with a wish. */
        String occasionKey,
        Person person,
        /* True when the celebration is the viewer's own. */
        boolean mine,
        /* 1-3 for TOP_PERFORMER; null for a birthday. */
        Integer rank,
        /* The age turned today, for a BIRTHDAY; null for TOP_PERFORMER. */
        Integer age,
        /* "November 2026" for TOP_PERFORMER; null for a birthday. */
        String periodLabel,
        int wishCount,
        /* The viewer's own wish, once sent; null before. */
        CelebrationWishResponse myWish,
        /* Newest first, at most 30. */
        List<CelebrationWishResponse> wishes
) {

    @Builder
    public record Person(UUID id, String fullName, String avatarUrl, String positionName) {
    }
}
