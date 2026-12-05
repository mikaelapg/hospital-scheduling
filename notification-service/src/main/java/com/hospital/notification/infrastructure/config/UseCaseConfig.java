package com.hospital.notification.infrastructure.config;

import com.hospital.notification.core.application.HandleAppointmentEventUseCase;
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
                                                                TransactionRunner transactionRunner,
                                                                @Value("${app.reminder.advance-hours}") long hours) {
        return new HandleAppointmentEventUseCase(reminderGateway, processedEventGateway, transactionRunner,
                Duration.ofHours(hours));
    }
}
