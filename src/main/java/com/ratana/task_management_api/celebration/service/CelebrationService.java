package com.ratana.task_management_api.celebration.service;

import com.ratana.task_management_api.celebration.dto.CelebrationResponse;
import com.ratana.task_management_api.celebration.dto.CelebrationWishResponse;
import com.ratana.task_management_api.celebration.dto.ReceivedWishResponse;
import com.ratana.task_management_api.celebration.dto.SendWishRequest;
import com.ratana.task_management_api.common.pagination.PageResponse;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;

import java.util.List;

public interface CelebrationService {

    /** Today's birthdays and this week's top performers around the viewer (department, manager, reports). */
    List<CelebrationResponse> today(UserPrincipal viewer);

    /** Sends a wish (message, optional emoji or sticker) for one of the viewer's current celebrations; one per person per celebration. */
    CelebrationWishResponse sendWish(UserPrincipal sender, SendWishRequest request);

    /** Every wish the viewer has received, newest first, including celebrations that are over. */
    PageResponse<ReceivedWishResponse> receivedWishes(UserPrincipal viewer, int page, int size);
}
