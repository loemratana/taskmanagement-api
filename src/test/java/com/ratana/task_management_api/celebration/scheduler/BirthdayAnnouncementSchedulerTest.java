package com.ratana.task_management_api.celebration.scheduler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class BirthdayAnnouncementSchedulerTest {

    private static final LocalDateTime DAY = LocalDateTime.of(2026, 12, 8, 0, 0);

    @Test
    @DisplayName("Catch-up runs on start only once today's announcement time has passed")
    void isDueToday() {
        String eightAm = "0 0 8 * * *";
        assertThat(BirthdayAnnouncementScheduler.isDueToday(eightAm, DAY.withHour(7).withMinute(59))).isFalse();
        assertThat(BirthdayAnnouncementScheduler.isDueToday(eightAm, DAY.withHour(8))).isTrue();
        assertThat(BirthdayAnnouncementScheduler.isDueToday(eightAm, DAY.withHour(23))).isTrue();
        assertThat(BirthdayAnnouncementScheduler.isDueToday("0 0 8 * * MON", DAY.withHour(9))).isFalse(); // a Tuesday
        assertThat(BirthdayAnnouncementScheduler.isDueToday(" - ", DAY.withHour(9))).isFalse();
    }
}
