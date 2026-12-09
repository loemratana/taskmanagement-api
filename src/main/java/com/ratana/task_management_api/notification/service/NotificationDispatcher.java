package com.ratana.task_management_api.notification.service;

import com.ratana.task_management_api.notification.entity.Notification;

import java.util.UUID;

/**
 * Single channel fan-out path. The retry scheduler reuses {@link #retryById(UUID)}.
 * <p>
 * No transaction wraps a send. Email, Telegram and FCM calls can take seconds, and a transaction
 * open around them would hold a pooled DB connection the whole time, so a slow provider could
 * starve API requests of connections. Instead every read and every status write is its own short
 * repository call, and the network call happens between them with no connection held.
 */
public interface NotificationDispatcher {

    void dispatch(Notification notification);

    /**
     * Retries one failed delivery, or sends one whose first dispatch was lost (still PENDING). Re-reads
     * it fresh, so it never acts on a stale copy, and like {@link #dispatch} holds no transaction while
     * sending. Returns true if the send succeeded.
     */
    boolean retryById(UUID deliveryId);
}
