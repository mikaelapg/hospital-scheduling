package com.hospital.scheduling.core.application.appointment;

/** Recorte do histórico de consultas de um paciente. */
public enum AppointmentFilter {
    /** Todas as consultas, em qualquer situação. */
    ALL,
    /** Só as agendadas que ainda vão acontecer. */
    UPCOMING,
    /** Só as que já passaram do horário, em qualquer situação. */
    PAST
}
