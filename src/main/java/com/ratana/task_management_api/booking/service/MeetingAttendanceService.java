package com.ratana.task_management_api.booking.service;

import com.ratana.task_management_api.booking.dto.response.AttendanceResponse;
import com.ratana.task_management_api.booking.dto.response.AttendanceResponse.CheckInResult;
import com.ratana.task_management_api.booking.dto.response.CheckInCodeResponse;
import com.ratana.task_management_api.booking.dto.response.CheckInCodeResponse.RoomDisplay;
import com.ratana.task_management_api.infrastructure.security.UserPrincipal;

import java.time.Instant;
import java.util.UUID;

/**
 * Meeting attendance: attendees check in by scanning the meeting's rotating QR code; the
 * organizer (or bookings:manage:any) shows that code and keeps a checklist they can correct.
 * Invitees still unknown after the meeting are marked ABSENT by {@link #finalizeAttendance}.
 */
public interface MeetingAttendanceService {

    /** Code for the organizer to show. Opening it also marks the organizer present. */
    CheckInCodeResponse checkInCode(UUID bookingId, UserPrincipal actor);

    /** For a display at the room's door: the meeting checking in now, and the next one. */
    RoomDisplay roomDisplay(UUID roomId);

    /** An attendee scanned a code. Idempotent: scanning twice keeps the first check-in. */
    CheckInResult checkIn(String scannedCode, UserPrincipal actor);

    AttendanceResponse attendance(UUID bookingId, UserPrincipal actor);

    /** Organizer sets one invitee's status; UNKNOWN clears it. */
    AttendanceResponse mark(UUID bookingId, UUID userId, String status, String note, UserPrincipal actor);

    /** Writes ABSENT for every invitee still without a record once the meeting is over. */
    int finalizeAttendance(UUID bookingId);

    Instant finalizeCutoff();
}
