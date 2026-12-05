package com.hospital.scheduling.core.application.event;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Evento publicado para os outros serviços quando uma consulta é criada ou alterada.
 * <p>
 * Leva tudo o que o serviço de notificações precisa para avisar o paciente (nome, e-mail,
 * médico, data), para que ele não precise consultar este serviço. Não leva as anotações
 * clínicas: elas não saem do serviço de agendamento.
 *
 * @param eventId     identificador único do evento; o consumidor o usa para não processar a
 *                    mesma mensagem duas vezes
 * @param scheduledAt data e hora da consulta, no horário local do hospital
 * @param occurredAt  quando o evento aconteceu, com o fuso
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
