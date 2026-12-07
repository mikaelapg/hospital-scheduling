package com.hospital.notification.core.application;

import com.hospital.notification.core.domain.AppointmentEvent;
import com.hospital.notification.core.domain.AppointmentReminder;
import com.hospital.notification.core.domain.NotificationKind;
import com.hospital.notification.core.domain.NotificationMessages;
import com.hospital.notification.core.domain.ReminderStatus;
import com.hospital.notification.core.gateway.NotificationGateway;
import com.hospital.notification.core.gateway.ProcessedEventGateway;
import com.hospital.notification.core.gateway.ReminderGateway;
import com.hospital.notification.core.gateway.TransactionRunner;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * Aplica um evento de consulta ao lembrete dela.
 * <ul>
 *   <li>Agendada ou remarcada: lembrete pendente para {@code advance} antes da consulta.</li>
 *   <li>Cancelada: o lembrete é cancelado.</li>
 *   <li>Realizada: o lembrete não é mais necessário.</li>
 * </ul>
 * Agendamento, remarcação e cancelamento também põem na fila um aviso imediato ao paciente
 * (confirmação, nova data, cancelamento). O e-mail não é enviado aqui: ele entra na fila de
 * avisos e o despachante envia depois, para que uma falha no servidor de e-mail não faça a
 * mensagem do RabbitMQ ser tentada de novo.
 * <p>
 * O registro do evento como processado, o lembrete e o aviso são gravados na mesma transação:
 * se algo falhar, nada fica gravado, e a nova tentativa processa o evento do zero.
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
    private final NotificationGateway notificationGateway;
    private final TransactionRunner transactionRunner;
    private final Duration advance;
    private final Clock clock;

    public HandleAppointmentEventUseCase(ReminderGateway reminderGateway, ProcessedEventGateway processedEventGateway,
                                         NotificationGateway notificationGateway, TransactionRunner transactionRunner,
                                         Duration advance, Clock clock) {
        this.reminderGateway = reminderGateway;
        this.processedEventGateway = processedEventGateway;
        this.notificationGateway = notificationGateway;
        this.transactionRunner = transactionRunner;
        this.advance = advance;
        this.clock = clock;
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
            AppointmentReminder saved = reminderGateway.save(switch (event.type()) {
                case SCHEDULED, RESCHEDULED -> AppointmentReminder.pendingFor(event, advance);
                case CANCELLED -> AppointmentReminder.closedFor(event, advance, ReminderStatus.CANCELLED);
                case COMPLETED -> AppointmentReminder.closedFor(event, advance, ReminderStatus.SKIPPED);
            });
            immediateNoticeFor(event)
                    .flatMap(kind -> NotificationMessages.build(kind, saved, LocalDateTime.now(clock)))
                    .ifPresent(notificationGateway::save);
            return Outcome.APPLIED;
        });
    }

    /** Aviso que sai logo, sem esperar a hora do lembrete. Consulta realizada não gera aviso. */
    private static Optional<NotificationKind> immediateNoticeFor(AppointmentEvent event) {
        return switch (event.type()) {
            case SCHEDULED -> Optional.of(NotificationKind.CONFIRMATION);
            case RESCHEDULED -> Optional.of(NotificationKind.RESCHEDULE);
            case CANCELLED -> Optional.of(NotificationKind.CANCELLATION);
            case COMPLETED -> Optional.empty();
        };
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
