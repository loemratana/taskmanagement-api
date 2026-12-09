package com.ratana.task_management_api.celebration.service;

import com.ratana.task_management_api.celebration.event.CelebrationWishSentEvent;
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

/** Tells the person about a wish (in-app and push), only once the wish is committed. */
@Component
@Slf4j
@RequiredArgsConstructor
public class CelebrationWishNotifier {

    static final String REFERENCE_TYPE = "CELEBRATION";

    private final NotificationService notificationService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onWishSent(CelebrationWishSentEvent event) {
        try {
            notificationService.send(NotificationRequest.builder()
                    .recipientId(event.recipientId())
                    .senderId(event.senderId())
                    .title(event.title())
                    .message(event.message())
                    .type(NotificationType.CELEBRATION_WISH)
                    .priority(NotificationPriority.LOW)
                    .referenceType(REFERENCE_TYPE)
                    .referenceId(event.wishId())
                    .metadata(Map.of("wishId", event.wishId().toString()))
                    .allowedChannels(EnumSet.of(NotificationChannel.IN_APP, NotificationChannel.PUSH))
                    .build());
        } catch (RuntimeException e) {
            log.warn("Celebration wish {} notification failed: {}", event.wishId(), e.getMessage());
        }
    }
}
