package com.hospital.notification.core.domain;

/** Tipo de aviso enviado ao paciente. */
public enum NotificationKind {
    /** Consulta agendada. */
    CONFIRMATION,
    /** Consulta remarcada. */
    RESCHEDULE,
    /** Consulta cancelada. */
    CANCELLATION,
    /** Lembrete antes da consulta. */
    REMINDER
}
