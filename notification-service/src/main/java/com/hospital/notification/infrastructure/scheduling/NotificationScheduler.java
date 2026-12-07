package com.hospital.notification.infrastructure.scheduling;

import com.hospital.notification.core.application.DispatchNotificationsUseCase;
import com.hospital.notification.core.application.QueueDueRemindersUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * A cada rodada: põe na fila os lembretes cuja hora chegou e depois envia tudo o que está
 * pendente na fila (os lembretes e os avisos de confirmação, remarcação e cancelamento).
 */
@Configuration
@EnableScheduling
public class NotificationScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationScheduler.class);

    private final QueueDueRemindersUseCase queueDueReminders;
    private final DispatchNotificationsUseCase dispatchNotifications;

    public NotificationScheduler(QueueDueRemindersUseCase queueDueReminders,
                                 DispatchNotificationsUseCase dispatchNotifications) {
        this.queueDueReminders = queueDueReminders;
        this.dispatchNotifications = dispatchNotifications;
    }

    @Scheduled(fixedDelayString = "${app.notifications.interval-ms}")
    public void run() {
        int reminders = queueDueReminders.execute();
        DispatchNotificationsUseCase.Result result = dispatchNotifications.execute();
        if (reminders > 0 || result.sent() > 0 || result.failed() > 0) {
            log.info("Lembretes na fila: {}; avisos enviados: {}; falhas: {}", reminders, result.sent(), result.failed());
        }
    }
}
