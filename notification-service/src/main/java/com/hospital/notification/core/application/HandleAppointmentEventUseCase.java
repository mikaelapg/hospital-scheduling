package com.hospital.notification.core.application;

import com.hospital.notification.core.domain.AppointmentEvent;
import com.hospital.notification.core.domain.AppointmentReminder;
import com.hospital.notification.core.domain.ReminderStatus;
import com.hospital.notification.core.gateway.ProcessedEventGateway;
import com.hospital.notification.core.gateway.ReminderGateway;
import com.hospital.notification.core.gateway.TransactionRunner;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Aplica um evento de consulta ao lembrete dela.
 * <ul>
 *   <li>Agendada ou remarcada: lembrete pendente para {@code advance} antes da consulta.</li>
 *   <li>Cancelada: o lembrete é cancelado.</li>
 *   <li>Realizada: o lembrete não é mais necessário.</li>
 * </ul>
 * O registro do evento como processado e a gravação do lembrete acontecem na mesma transação:
 * se a gravação falhar, o evento também não fica marcado, e a nova tentativa o processa.
 */
public class HandleAppointmentEventUseCase {

    /** O que aconteceu com o evento. */
    public enum Outcome {
        /** O lembrete foi criado ou atualizado. */
        APPLIED,
        /** O evento já tinha sido processado: mensagem repetida, nada muda. */
        DUPLICATE,
        /** O lembrete já reflete um evento mais novo: este chegou atrasado e é ignorado. */
        OUTDATED
    }

    private final ReminderGateway reminderGateway;
    private final ProcessedEventGateway processedEventGateway;
    private final TransactionRunner transactionRunner;
    private final Duration advance;

    public HandleAppointmentEventUseCase(ReminderGateway reminderGateway, ProcessedEventGateway processedEventGateway,
                                         TransactionRunner transactionRunner, Duration advance) {
        this.reminderGateway = reminderGateway;
        this.processedEventGateway = processedEventGateway;
        this.transactionRunner = transactionRunner;
        this.advance = advance;
    }

    public Outcome execute(AppointmentEvent event) {
        validate(event);
        return transactionRunner.inTransaction(() -> {
            if (!processedEventGateway.markProcessed(event.eventId())) {
                return Outcome.DUPLICATE;
            }
            Optional<AppointmentReminder> current = reminderGateway.findByAppointmentId(event.appointmentId());
            if (current.isPresent() && current.get().isNewerThan(event)) {
                return Outcome.OUTDATED;
            }
            reminderGateway.save(switch (event.type()) {
                case SCHEDULED, RESCHEDULED -> AppointmentReminder.pendingFor(event, advance);
                case CANCELLED -> AppointmentReminder.closedFor(event, advance, ReminderStatus.CANCELLED);
                case COMPLETED -> AppointmentReminder.closedFor(event, advance, ReminderStatus.SKIPPED);
            });
            return Outcome.APPLIED;
        });
    }

    /**
     * Uma mensagem sem os campos essenciais não tem como ser processada, nem tentando de novo:
     * a exceção faz a mensagem ir para a fila de mensagens mortas.
     */
    private static void validate(AppointmentEvent event) {
        Objects.requireNonNull(event, "evento");
        if (event.eventId() == null || event.type() == null || event.appointmentId() == null
                || event.scheduledAt() == null || event.occurredAt() == null) {
            throw new InvalidEventException("Evento sem eventId, type, appointmentId, scheduledAt ou occurredAt: "
                    + event);
        }
    }
}
