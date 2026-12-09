package com.ratana.task_management_api.celebration.scheduler;

import com.ratana.task_management_api.celebration.service.BirthdayAnnouncementService;
import com.ratana.task_management_api.common.time.BusinessClock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Announces today's birthdays every morning (08:00 business time by default). Set the cron to "-"
 * to turn it off. A run missed because the server was down is caught up when it starts, later that
 * day; announcing is idempotent, so a normal restart sends nothing twice.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class BirthdayAnnouncementScheduler {

    static final String DISABLED = "-";

    private final BirthdayAnnouncementService announcementService;
    private final BusinessClock businessClock;

    @Value("${app.celebrations.birthday-cron:0 0 8 * * *}")
    private String birthdayCron;

    @EventListener(ApplicationReadyEvent.class)
    public void catchUpMissed() {
        if (!isDueToday(birthdayCron, LocalDateTime.ofInstant(businessClock.now(), businessClock.zone()))) {
            return;
        }
        try {
            int announced = announcementService.announceToday();
            if (announced > 0) {
                log.info("Caught up {} birthday announcement(s)", announced);
            }
        } catch (RuntimeException e) {
            log.error("Catching up birthday announcements failed", e);
        }
    }

    @SchedulerLock(name = "celebration-birthdays", lockAtLeastFor = "PT5M", lockAtMostFor = "PT30M")
    @Scheduled(cron = "${app.celebrations.birthday-cron:0 0 8 * * *}", zone = "${app.reminder.default-timezone:Asia/Phnom_Penh}")
    public void announceToday() {
        log.info("Birthday announcement starting");
        announcementService.announceToday();
    }

    /** True when the cron is on and its first run today is already past at {@code now}. */
    static boolean isDueToday(String cron, LocalDateTime now) {
        if (DISABLED.equals(cron.trim())) {
            return false;
        }
        LocalDateTime firstToday = CronExpression.parse(cron).next(now.toLocalDate().atStartOfDay().minusNanos(1));
        return firstToday != null && !firstToday.isAfter(now) && firstToday.toLocalDate().equals(now.toLocalDate());
    }
}
