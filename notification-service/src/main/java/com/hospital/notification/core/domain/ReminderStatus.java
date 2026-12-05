package com.hospital.notification.core.domain;

/** Situação do lembrete de uma consulta. */
public enum ReminderStatus {
    /** Esperando a hora de ser enviado. */
    PENDING,
    /** Já enviado ao paciente. */
    SENT,
    /** A consulta foi cancelada: o lembrete não sai mais. */
    CANCELLED,
    /** A consulta já foi realizada: o lembrete não é mais necessário. */
    SKIPPED
}
