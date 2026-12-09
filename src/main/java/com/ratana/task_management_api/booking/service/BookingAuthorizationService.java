package com.ratana.task_management_api.booking.service;

import com.ratana.task_management_api.booking.exception.BookingScopeException;
import com.ratana.task_management_api.booking.entity.MeetingBooking;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import com.ratana.task_management_api.booking.service.BookingAudienceResolver.ResolvedAudience;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Booking authorization.
 * <ul>
 *   <li><b>RBAC</b> — what a user may do at all ({@code bookings:create}, {@code bookings:view:all},
 *       {@code bookings:manage:any}) comes from role permissions, checked on the controller.</li>
 *   <li><b>ABAC</b> — whom a user may invite depends on their attributes: own department,
 *       direct reports, and departments an admin assigned in {@code user_booking_scopes}.</li>
 * </ul>
 * Invite scopes (a user may hold several; they add up):
 * <pre>
 *   bookings:invite:all        any department, position or user
 *   bookings:invite:assigned   own department + admin-assigned departments
 *   bookings:invite:department own department
 *   bookings:invite:team       direct reports only (individual users)
 *   none of the above          only the organizer themself
 * </pre>
 */
public interface BookingAuthorizationService {

    String INVITE_ALL = "bookings:invite:all";

    String INVITE_ASSIGNED = "bookings:invite:assigned";

    String INVITE_DEPARTMENT = "bookings:invite:department";

    String INVITE_TEAM = "bookings:invite:team";

    String VIEW_ALL = "bookings:view:all";

    String MANAGE_ANY = "bookings:manage:any";

    /** Throws {@link BookingScopeException} listing every target the actor may not invite. */
    void checkCanInvite(UserPrincipal actor, ResolvedAudience audience);

    /** Human-readable list of targets outside the actor's invite scope; empty when all are allowed. */
    List<String> scopeViolations(UserPrincipal actor, ResolvedAudience audience);

    /** Departments whose members, positions and whole membership the actor may invite. */
    Set<UUID> allowedDepartmentIds(UserPrincipal actor);

    /** Organizer, or anyone with {@code bookings:manage:any}, may edit or cancel. */
    boolean canManage(UserPrincipal actor, MeetingBooking booking);

    boolean canView(UserPrincipal actor, MeetingBooking booking);
}
