package com.hospital.scheduling.core.application.event;

/** O que aconteceu com a consulta. Vira a routing key da mensagem: {@code appointment.scheduled}, etc. */
public enum AppointmentEventType {
    SCHEDULED,
    RESCHEDULED,
    CANCELLED,
    COMPLETED;

    public String routingKey() {
        return "appointment." + name().toLowerCase();
    }
}
