package com.ratana.task_management_api.booking.service;

import com.ratana.task_management_api.booking.dto.response.BookingScopeResponse;

import java.util.Set;
import java.util.UUID;

/** Admin-managed ABAC attribute: which departments a user may invite (with bookings:invite:assigned). */
public interface BookingScopeService {

    BookingScopeResponse get(UUID userId);

    BookingScopeResponse replace(UUID userId, Set<UUID> departmentIds, UUID grantedById);
}
