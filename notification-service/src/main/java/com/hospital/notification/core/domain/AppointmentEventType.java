package com.hospital.notification.core.domain;

/** Tipos de evento de consulta que o serviço de agendamento publica. */
public enum AppointmentEventType {
    SCHEDULED,
    RESCHEDULED,
    CANCELLED,
    COMPLETED
}
