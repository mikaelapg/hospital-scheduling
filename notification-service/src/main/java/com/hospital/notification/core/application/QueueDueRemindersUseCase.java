package com.hospital.notification.core.application;

import com.hospital.notification.core.domain.AppointmentReminder;
import com.hospital.notification.core.domain.NotificationKind;
import com.hospital.notification.core.domain.NotificationMessages;
import com.hospital.notification.core.gateway.NotificationGateway;
import com.hospital.notification.core.gateway.ReminderGateway;
import com.hospital.notification.core.gateway.TransactionRunner;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Põe na fila de avisos os lembretes cuja hora chegou e marca cada um como enviado. Cada
 * lembrete é tratado na própria transação: lembrete marcado e aviso na fila, ou nenhum dos dois.
 */
public class QueueDueRemindersUseCase {

    private final ReminderGateway reminderGateway;
    private final NotificationGateway notificationGateway;
    private final TransactionRunner transactionRunner;
    private final Clock clock;
    private final int batchSize;

    public QueueDueRemindersUseCase(ReminderGateway reminderGateway, NotificationGateway notificationGateway,
                                    TransactionRunner transactionRunner, Clock clock, int batchSize) {
        this.reminderGateway = reminderGateway;
        this.notificationGateway = notificationGateway;
        this.transactionRunner = transactionRunner;
        this.clock = clock;
        this.batchSize = batchSize;
    }

    /** @return quantos lembretes foram para a fila */
    public int execute() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<AppointmentReminder> due = reminderGateway.findDue(now, batchSize);
        for (AppointmentReminder reminder : due) {
            transactionRunner.inTransaction(() -> {
                NotificationMessages.build(NotificationKind.REMINDER, reminder, now)
                        .ifPresent(notificationGateway::save);
                return reminderGateway.save(reminder.markSent(now));
            });
        }
        return due.size();
    }
}
