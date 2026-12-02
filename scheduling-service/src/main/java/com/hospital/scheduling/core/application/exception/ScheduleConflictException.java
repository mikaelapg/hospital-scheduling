package com.hospital.scheduling.core.application.exception;

/** O médico já tem outra consulta agendada no horário pedido. */
public class ScheduleConflictException extends RuntimeException {

    public ScheduleConflictException(String message) {
        super(message);
    }
}
