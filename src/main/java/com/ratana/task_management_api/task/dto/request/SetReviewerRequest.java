package com.ratana.task_management_api.task.dto.request;

import java.util.UUID;

/** @param reviewerId who may review submitted work besides the creator; null to leave it to the creator alone */
public record SetReviewerRequest(UUID reviewerId) {
}
