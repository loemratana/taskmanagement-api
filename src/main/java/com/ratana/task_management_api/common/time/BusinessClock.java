package com.ratana.task_management_api.common.time;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * "Now" and "today" in the business timezone. Due dates and report days are business-timezone dates,
 * while the JVM runs in UTC in Docker, so day boundaries must never come from the server's zone.
 *
 * <p>The one place that reads {@code app.reminder.default-timezone}; inject this instead of reading it again.
 * Booking and performance keep their own zone settings ({@code app.booking.zone}, {@code app.performance.zone}).
 */
@Component
public class BusinessClock {

    private final Clock clock;
    private final ZoneId zone;

    @Autowired
    public BusinessClock(Clock clock, @Value("${app.reminder.default-timezone:Asia/Phnom_Penh}") String zone) {
        this(clock, ZoneId.of(zone));
    }

    public BusinessClock(Clock clock, ZoneId zone) {
        this.clock = clock;
        this.zone = zone;
    }

    /** For tests: a fixed instant in the given zone. */
    public static BusinessClock fixed(Instant instant, ZoneId zone) {
        return new BusinessClock(Clock.fixed(instant, zone), zone);
    }

    public ZoneId zone() {
        return zone;
    }

    public Instant now() {
        return clock.instant();
    }

    public LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), zone);
    }

    /** The business-timezone date of an instant, or null for null. */
    public LocalDate dateOf(Instant instant) {
        return instant == null ? null : LocalDate.ofInstant(instant, zone);
    }
}
