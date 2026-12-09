package com.ratana.task_management_api.user.service;

import com.ratana.task_management_api.user.dto.response.UserProgressResponse;

import java.util.UUID;

public interface UserProgressService {

    /** The person's on-time streak and this week's recap next to last week's. */
    UserProgressResponse getProgress(UUID userId);
}
