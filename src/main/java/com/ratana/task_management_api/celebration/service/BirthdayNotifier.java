package com.ratana.task_management_api.celebration.service;

import com.ratana.task_management_api.celebration.event.BirthdayAnnouncedEvent;
import com.ratana.task_management_api.notification.dto.request.NotificationRequest;
import com.ratana.task_management_api.notification.enums.NotificationChannel;
import com.ratana.task_management_api.notification.enums.NotificationPriority;
import com.ratana.task_management_api.notification.enums.NotificationType;
import com.ratana.task_management_api.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;

/**
 * The morning birthday notifications (in-app and push): "Happy birthday" to the person, and "It's
 * Sokha's birthday" to everyone who sees it in the app. Sent only once the announcement is committed.
 * Neither says the age or the year of birth.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class BirthdayNotifier {

    private final NotificationService notificationService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAnnounced(BirthdayAnnouncedEvent event) {
        String firstName = event.fullName().trim().split("\\s+")[0];
        send(event, event.personId(), "🎂 Happy birthday, " + firstName + "!",
                "Your team is celebrating you today. Open Celebrations to see their wishes.");
        int sent = 0;
        for (UUID celebrantId : event.celebrantIds()) {
            if (send(event, celebrantId, "🎂 It's " + event.fullName() + "'s birthday today",
                    "Send " + firstName + " a wish to make their day")) {
                sent++;
            }
        }
        log.info("Birthday of {}: notified {}/{} colleague(s)", event.personId(), sent, event.celebrantIds().size());
    }

    private boolean send(BirthdayAnnouncedEvent event, UUID recipientId, String title, String message) {
        try {
            notificationService.send(NotificationRequest.builder()
                    .recipientId(recipientId)
                    // Shown "from" the birthday person, so the notification carries their photo.
                    .senderId(event.personId())
                    .title(title)
                    .message(message)
                    .type(NotificationType.CELEBRATION_BIRTHDAY)
                    .priority(NotificationPriority.LOW)
                    .referenceType(CelebrationWishNotifier.REFERENCE_TYPE)
                    .referenceId(event.personId())
                    .metadata(Map.of("personId", event.personId().toString()))
                    .allowedChannels(EnumSet.of(NotificationChannel.IN_APP, NotificationChannel.PUSH))
                    .build());
            return true;
        } catch (RuntimeException e) {
            log.warn("Birthday notification for {} to {} failed: {}", event.personId(), recipientId, e.getMessage());
            return false;
        }
    }
}
