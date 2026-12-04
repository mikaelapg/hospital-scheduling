package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.gateway.AppointmentGateway;

import java.time.Clock;

/**
 * Registra que a consulta foi realizada, com as anotações do atendimento. Só médicos.
 * <p>
 * Qualquer médico pode concluir, não só o da consulta: num hospital, outro médico pode
 * assumir um atendimento (plantão, substituição).
 */
public class CompleteAppointmentUseCase {

    private final AppointmentGateway appointmentGateway;
    private final Clock clock;

    public CompleteAppointmentUseCase(AppointmentGateway appointmentGateway, Clock clock) {
        this.appointmentGateway = appointmentGateway;
        this.clock = clock;
    }

    public Appointment execute(CurrentUser user, Long appointmentId, String clinicalNotes) {
        DoctorOnly.check(user);
        Appointment current = appointmentGateway.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Consulta " + appointmentId + " não encontrada."));
        return appointmentGateway.save(current.complete(clinicalNotes, clock));
    }
}
