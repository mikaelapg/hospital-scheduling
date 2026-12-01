package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.gateway.AppointmentGateway;

/** Uma consulta pelo id. O paciente só vê as dele; médico e enfermeiro veem qualquer uma. */
public class GetAppointmentUseCase {

    private final AppointmentGateway appointmentGateway;

    public GetAppointmentUseCase(AppointmentGateway appointmentGateway) {
        this.appointmentGateway = appointmentGateway;
    }

    public Appointment execute(CurrentUser user, Long appointmentId) {
        Appointment appointment = appointmentGateway.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Consulta " + appointmentId + " não encontrada."));
        if (user.isPatient() && !appointment.getPatientId().equals(user.patientId())) {
            throw new ForbiddenOperationException("Pacientes só podem ver as próprias consultas.");
        }
        return appointment;
    }
}
