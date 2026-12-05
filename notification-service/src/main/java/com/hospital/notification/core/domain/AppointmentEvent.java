package com.hospital.notification.core.domain;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Evento de consulta recebido do serviço de agendamento.
 * <p>
 * É uma cópia do contrato da mensagem, e não uma classe compartilhada entre os serviços: cada
 * serviço evolui o próprio código, e o que os liga é só o formato JSON da mensagem. Campos que
 * este serviço não conhece são ignorados.
 */
public record AppointmentEvent(
        UUID eventId,
        AppointmentEventType type,
        Long appointmentId,
        Long patientId,
        String patientName,
        String patientEmail,
        Long doctorId,
        String doctorName,
        String doctorSpecialty,
        LocalDateTime scheduledAt,
        String reason,
        OffsetDateTime occurredAt) {
}
