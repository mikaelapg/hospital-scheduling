package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.gateway.AppointmentGateway;

/** Edita as anotações de uma consulta realizada: é a edição do histórico. Só médicos. */
public class UpdateClinicalNotesUseCase {

    private final AppointmentGateway appointmentGateway;

    public UpdateClinicalNotesUseCase(AppointmentGateway appointmentGateway) {
        this.appointmentGateway = appointmentGateway;
    }

    public Appointment execute(CurrentUser user, Long appointmentId, String clinicalNotes) {
        DoctorOnly.check(user);
        Appointment current = appointmentGateway.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Consulta " + appointmentId + " não encontrada."));
        return appointmentGateway.save(current.updateClinicalNotes(clinicalNotes));
    }
}
