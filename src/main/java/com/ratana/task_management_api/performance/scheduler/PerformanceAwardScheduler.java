package com.ratana.task_management_api.performance.scheduler;

import com.ratana.task_management_api.performance.config.PerformanceProperties;
import com.ratana.task_management_api.performance.service.PerformanceAwardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Month;

/**
 * Announces top performers at 09:00 business time: last month's on the 1st of every month, last
 * year's on 2 January (the 1st is a public holiday). Set a cron to "-" to turn that announcement off.
 * Publishing is idempotent. A run missed because the server was down (no server at 09:00 on the 1st)
 * is caught up when the server starts; it can also be done by hand: POST /api/v1/performance/awards/publish.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class PerformanceAwardScheduler {

    /** The cron value that turns an announcement off. */
    static final String DISABLED = "-";

    private final PerformanceAwardService awardService;
    private final PerformanceProperties properties;
    private final Clock clock;

    @Value("${app.performance.awards.monthly-cron:0 0 9 1 * *}")
    private String monthlyCron;

    @Value("${app.performance.awards.yearly-cron:0 0 9 2 1 *}")
    private String yearlyCron;

    /**
     * Catches up announcements whose time has passed but were never published, e.g. the server was
     * off at 09:00 on the 1st. Already-published departments are skipped, so a normal restart does nothing.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void catchUpMissed() {
        LocalDate today = LocalDate.now(clock.withZone(properties.zone()));
        try {
            if (!DISABLED.equals(monthlyCron.trim())) {
                int published = awardService.publishPreviousMonth();
                if (published > 0) {
                    log.info("Caught up {} missed monthly top-performer announcement(s)", published);
                }
            }
            // The yearly one is due on 2 January; catch it up during the rest of January.
            if (!DISABLED.equals(yearlyCron.trim()) && today.getMonth() == Month.JANUARY && today.getDayOfMonth() >= 2) {
                int published = awardService.publishPreviousYear();
                if (published > 0) {
                    log.info("Caught up {} missed yearly top-performer announcement(s)", published);
                }
            }
        } catch (RuntimeException e) {
            log.error("Catching up missed top-performer announcements failed", e);
        }
    }

    @SchedulerLock(name = "performance-award-monthly", lockAtLeastFor = "PT5M", lockAtMostFor = "PT30M")
    @Scheduled(cron = "${app.performance.awards.monthly-cron:0 0 9 1 * *}",
            zone = "${app.performance.zone:Asia/Phnom_Penh}")
    public void announceLastMonth() {
        log.info("Monthly top-performer announcement starting");
        awardService.publishPreviousMonth();
    }

    @SchedulerLock(name = "performance-award-yearly", lockAtLeastFor = "PT5M", lockAtMostFor = "PT30M")
    @Scheduled(cron = "${app.performance.awards.yearly-cron:0 0 9 2 1 *}",
            zone = "${app.performance.zone:Asia/Phnom_Penh}")
    public void announceLastYear() {
        log.info("Yearly top-performer announcement starting");
        awardService.publishPreviousYear();
    }
}
