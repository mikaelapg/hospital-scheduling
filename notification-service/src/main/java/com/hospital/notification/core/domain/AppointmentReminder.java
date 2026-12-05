package com.hospital.notification.core.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * Lembrete de uma consulta, um por consulta.
 * <p>
 * Guarda uma cópia dos dados da consulta que vieram no último evento (paciente, médico, data),
 * para que o envio do lembrete não dependa do serviço de agendamento estar no ar.
 * <p>
 * {@code lastEventAt} é a hora do último evento aplicado. Mensagens podem chegar fora de ordem
 * (uma tentativa repetida, por exemplo); um evento mais antigo que o último aplicado é ignorado,
 * para não "desfazer" um cancelamento com um agendamento que chegou atrasado.
 */
public final class AppointmentReminder {

    private final Long appointmentId;
    private final String patientName;
    private final String patientEmail;
    private final String doctorName;
    private final String doctorSpecialty;
    private final LocalDateTime scheduledAt;
    private final String reason;
    private final ReminderStatus status;
    private final LocalDateTime remindAt;
    private final LocalDateTime sentAt;
    private final OffsetDateTime lastEventAt;

    public AppointmentReminder(Long appointmentId, String patientName, String patientEmail, String doctorName,
                               String doctorSpecialty, LocalDateTime scheduledAt, String reason,
                               ReminderStatus status, LocalDateTime remindAt, LocalDateTime sentAt,
                               OffsetDateTime lastEventAt) {
        this.appointmentId = Objects.requireNonNull(appointmentId, "appointmentId");
        this.patientName = patientName;
        this.patientEmail = patientEmail;
        this.doctorName = doctorName;
        this.doctorSpecialty = doctorSpecialty;
        this.scheduledAt = Objects.requireNonNull(scheduledAt, "scheduledAt");
        this.reason = reason;
        this.status = Objects.requireNonNull(status, "status");
        this.remindAt = Objects.requireNonNull(remindAt, "remindAt");
        this.sentAt = sentAt;
        this.lastEventAt = Objects.requireNonNull(lastEventAt, "lastEventAt");
    }

    /**
     * Lembrete pendente para uma consulta agendada ou remarcada: sai {@code advance} antes da
     * consulta. Remarcar depois de o lembrete ter saído gera um lembrete novo para a nova data.
     */
    public static AppointmentReminder pendingFor(AppointmentEvent event, Duration advance) {
        return new AppointmentReminder(event.appointmentId(), event.patientName(), event.patientEmail(),
                event.doctorName(), event.doctorSpecialty(), event.scheduledAt(), event.reason(),
                ReminderStatus.PENDING, event.scheduledAt().minus(advance), null, event.occurredAt());
    }

    /** Lembrete encerrado (consulta cancelada ou realizada): não vai mais ser enviado. */
    public static AppointmentReminder closedFor(AppointmentEvent event, Duration advance, ReminderStatus status) {
        if (status != ReminderStatus.CANCELLED && status != ReminderStatus.SKIPPED) {
            throw new IllegalArgumentException("Um lembrete encerrado fica CANCELLED ou SKIPPED, não " + status);
        }
        return new AppointmentReminder(event.appointmentId(), event.patientName(), event.patientEmail(),
                event.doctorName(), event.doctorSpecialty(), event.scheduledAt(), event.reason(),
                status, event.scheduledAt().minus(advance), null, event.occurredAt());
    }

    /** Indica se um evento é mais antigo que o último aplicado a este lembrete. */
    public boolean isNewerThan(AppointmentEvent event) {
        return lastEventAt.isAfter(event.occurredAt());
    }

    /** Registra que o lembrete foi enviado. */
    public AppointmentReminder markSent(LocalDateTime when) {
        return new AppointmentReminder(appointmentId, patientName, patientEmail, doctorName, doctorSpecialty,
                scheduledAt, reason, ReminderStatus.SENT, remindAt, when, lastEventAt);
    }

    public Long getAppointmentId() {
        return appointmentId;
    }

    public String getPatientName() {
        return patientName;
    }

    public String getPatientEmail() {
        return patientEmail;
    }

    public String getDoctorName() {
        return doctorName;
    }

    public String getDoctorSpecialty() {
        return doctorSpecialty;
    }

    public LocalDateTime getScheduledAt() {
        return scheduledAt;
    }

    public String getReason() {
        return reason;
    }

    public ReminderStatus getStatus() {
        return status;
    }

    public LocalDateTime getRemindAt() {
        return remindAt;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public OffsetDateTime getLastEventAt() {
        return lastEventAt;
    }
}
