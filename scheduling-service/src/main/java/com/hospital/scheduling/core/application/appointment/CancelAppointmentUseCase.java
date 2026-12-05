package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.event.AppointmentEventRecorder;
import com.hospital.scheduling.core.application.event.AppointmentEventType;
import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.gateway.AppointmentGateway;
import com.hospital.scheduling.core.gateway.TransactionRunner;

/** Cancela uma consulta agendada, liberando o horário do médico. Só médicos e enfermeiros podem cancelar. */
public class CancelAppointmentUseCase {

    private final AppointmentGateway appointmentGateway;
    private final AppointmentEventRecorder eventRecorder;
    private final TransactionRunner transactionRunner;

    public CancelAppointmentUseCase(AppointmentGateway appointmentGateway, AppointmentEventRecorder eventRecorder,
                                    TransactionRunner transactionRunner) {
        this.appointmentGateway = appointmentGateway;
        this.eventRecorder = eventRecorder;
        this.transactionRunner = transactionRunner;
    }

    public Appointment execute(CurrentUser user, Long appointmentId) {
        StaffOnly.check(user);
        Appointment current = appointmentGateway.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Consulta " + appointmentId + " não encontrada."));
        Appointment cancelled = current.cancel();
        return transactionRunner.inTransaction(() -> {
            Appointment saved = appointmentGateway.save(cancelled);
            eventRecorder.record(AppointmentEventType.CANCELLED, saved);
            return saved;
        });
    }
}
