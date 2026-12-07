package com.ratana.task_management_api.user.util;

import com.ratana.task_management_api.infrastructure.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.MonthDay;
import java.time.Period;
import java.util.UUID;

/**
 * Birthdays are shared (day, month and age), the full date of birth is not: only the person
 * themselves and people who can edit users (admins, HR) see it.
 */
public final class BirthdayPrivacy {

    static final String FULL_DATE_AUTHORITY = "users:update";

    private BirthdayPrivacy() {
    }

    /** True when the signed-in caller may see {@code userId}'s full date of birth. */
    public static boolean canSeeFullDate(UUID userId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return false;
        }
        return principal.getId().equals(userId) || authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(FULL_DATE_AUTHORITY::equals);
    }

    /** "12-07" for 7 December; null without a date of birth. */
    public static String birthday(LocalDate dateOfBirth) {
        return dateOfBirth == null ? null : "%02d-%02d".formatted(dateOfBirth.getMonthValue(), dateOfBirth.getDayOfMonth());
    }

    /** Whole years on {@code today}; null without a date of birth. */
    public static Integer age(LocalDate dateOfBirth, LocalDate today) {
        return dateOfBirth == null ? null : Period.between(dateOfBirth, today).getYears();
    }

    /** Same month and day; a 29 February birthday is celebrated on the 28th in other years. */
    public static boolean isBirthday(LocalDate dateOfBirth, LocalDate today) {
        if (dateOfBirth == null) {
            return false;
        }
        MonthDay birthday = MonthDay.from(dateOfBirth);
        if (birthday.equals(MonthDay.of(2, 29)) && !today.isLeapYear()) {
            birthday = MonthDay.of(2, 28);
        }
        return birthday.equals(MonthDay.from(today));
    }
}
