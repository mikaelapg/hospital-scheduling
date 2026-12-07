package com.hospital.notification.core.application;

import com.hospital.notification.core.domain.Notification;
import com.hospital.notification.core.gateway.NotificationGateway;
import com.hospital.notification.core.gateway.NotificationSender;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Envia os avisos pendentes da fila. Um aviso que falha continua pendente e é tentado de novo na
 * próxima rodada, até {@code maxAttempts}; depois fica como falho, com o último erro guardado.
 */
public class DispatchNotificationsUseCase {

    /** Quantos avisos saíram e quantos falharam nesta rodada. */
    public record Result(int sent, int failed) {
    }

    private final NotificationGateway notificationGateway;
    private final NotificationSender sender;
    private final Clock clock;
    private final int batchSize;
    private final int maxAttempts;

    public DispatchNotificationsUseCase(NotificationGateway notificationGateway, NotificationSender sender,
                                        Clock clock, int batchSize, int maxAttempts) {
        this.notificationGateway = notificationGateway;
        this.sender = sender;
        this.clock = clock;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
    }

    public Result execute() {
        int sent = 0;
        int failed = 0;
        for (Notification notification : notificationGateway.findPending(batchSize)) {
            try {
                sender.send(notification.getRecipient(), notification.getSubject(), notification.getBody());
                notificationGateway.save(notification.markSent(LocalDateTime.now(clock)));
                sent++;
            } catch (RuntimeException e) {
                notificationGateway.save(notification.markAttemptFailed(e.getMessage(), maxAttempts));
                failed++;
            }
        }
        return new Result(sent, failed);
    }
}
