package com.ratana.task_management_api.performance.scheduler;

import com.ratana.task_management_api.performance.config.PerformanceProperties;
import com.ratana.task_management_api.performance.service.PerformanceAwardService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PerformanceAwardSchedulerTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Phnom_Penh");

    @Mock private PerformanceAwardService awardService;

    private PerformanceAwardScheduler scheduler(LocalDate today, String monthlyCron, String yearlyCron) {
        PerformanceProperties properties = mock(PerformanceProperties.class);
        when(properties.zone()).thenReturn(ZONE);
        Clock clock = Clock.fixed(today.atTime(8, 0).atZone(ZONE).toInstant(), ZONE);
        PerformanceAwardScheduler scheduler = new PerformanceAwardScheduler(awardService, properties, clock);
        ReflectionTestUtils.setField(scheduler, "monthlyCron", monthlyCron);
        ReflectionTestUtils.setField(scheduler, "yearlyCron", yearlyCron);
        return scheduler;
    }

    @Test
    @DisplayName("On startup, publishes last month's announcement if the 1st's run was missed")
    void catchesUpMonth() {
        scheduler(LocalDate.of(2026, 12, 7), "0 0 9 1 * *", "0 0 9 2 1 *").catchUpMissed();

        verify(awardService).publishPreviousMonth();
        verify(awardService, never()).publishPreviousYear();
    }

    @Test
    @DisplayName("In January (from the 2nd), also catches up last year's")
    void catchesUpYear() {
        scheduler(LocalDate.of(2027, 1, 10), "0 0 9 1 * *", "0 0 9 2 1 *").catchUpMissed();

        verify(awardService).publishPreviousMonth();
        verify(awardService).publishPreviousYear();
    }

    @Test
    @DisplayName("A turned-off announcement (cron \"-\") is not caught up")
    void respectsDisabled() {
        scheduler(LocalDate.of(2027, 1, 10), "-", "-").catchUpMissed();

        verify(awardService, never()).publishPreviousMonth();
        verify(awardService, never()).publishPreviousYear();
    }
}
