package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.gateway.AppointmentGateway;

/** Cancela uma consulta agendada, liberando o horário do médico. Só médicos e enfermeiros podem cancelar. */
public class CancelAppointmentUseCase {

    private final AppointmentGateway appointmentGateway;

    public CancelAppointmentUseCase(AppointmentGateway appointmentGateway) {
        this.appointmentGateway = appointmentGateway;
    }

    public Appointment execute(CurrentUser user, Long appointmentId) {
        StaffOnly.check(user);
        Appointment current = appointmentGateway.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Consulta " + appointmentId + " não encontrada."));
        return appointmentGateway.save(current.cancel());
    }
}
