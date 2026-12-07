package com.hospital.notification.infrastructure.config;

import com.hospital.notification.core.application.DispatchNotificationsUseCase;
import com.hospital.notification.core.application.HandleAppointmentEventUseCase;
import com.hospital.notification.core.application.QueueDueRemindersUseCase;
import com.hospital.notification.core.gateway.NotificationGateway;
import com.hospital.notification.core.gateway.NotificationSender;
import com.hospital.notification.core.gateway.ProcessedEventGateway;
import com.hospital.notification.core.gateway.ReminderGateway;
import com.hospital.notification.core.gateway.TransactionRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;

@Configuration
public class UseCaseConfig {

    @Bean
    Clock clock(@Value("${app.time-zone}") String timeZone) {
        return Clock.system(ZoneId.of(timeZone));
    }

    @Bean
    HandleAppointmentEventUseCase handleAppointmentEventUseCase(ReminderGateway reminderGateway,
                                                                ProcessedEventGateway processedEventGateway,
                                                                NotificationGateway notificationGateway,
                                                                TransactionRunner transactionRunner,
                                                                @Value("${app.reminder.advance-hours}") long hours,
                                                                Clock clock) {
        return new HandleAppointmentEventUseCase(reminderGateway, processedEventGateway, notificationGateway,
                transactionRunner, Duration.ofHours(hours), clock);
    }

    @Bean
    QueueDueRemindersUseCase queueDueRemindersUseCase(ReminderGateway reminderGateway,
                                                      NotificationGateway notificationGateway,
                                                      TransactionRunner transactionRunner, Clock clock,
                                                      @Value("${app.notifications.batch-size}") int batchSize) {
        return new QueueDueRemindersUseCase(reminderGateway, notificationGateway, transactionRunner, clock, batchSize);
    }

    @Bean
    DispatchNotificationsUseCase dispatchNotificationsUseCase(NotificationGateway notificationGateway,
                                                              NotificationSender sender, Clock clock,
                                                              @Value("${app.notifications.batch-size}") int batchSize,
                                                              @Value("${app.notifications.max-attempts}") int maxAttempts) {
        return new DispatchNotificationsUseCase(notificationGateway, sender, clock, batchSize, maxAttempts);
    }
}
