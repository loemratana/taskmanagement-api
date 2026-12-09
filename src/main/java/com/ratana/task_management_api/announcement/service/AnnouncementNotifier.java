package com.ratana.task_management_api.announcement.service;

import java.util.UUID;

/** Sends one SYSTEM_ANNOUNCEMENT notification per recipient, limited to the channels the author ticked. */
public interface AnnouncementNotifier {

    /**
     * @Transactional is required: NotificationService.send registers an after-commit
     * dispatch hook that needs an active transaction.
     */
    void notifyRecipients(UUID announcementId, UUID actorId);
}
