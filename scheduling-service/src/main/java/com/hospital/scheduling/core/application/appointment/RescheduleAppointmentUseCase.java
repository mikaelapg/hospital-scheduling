package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.exception.ScheduleConflictException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.gateway.AppointmentGateway;
import com.hospital.scheduling.core.gateway.DoctorGateway;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Remarca uma consulta agendada: troca o médico, a data e hora e/ou o motivo. Os campos não
 * informados ({@code null}) continuam como estão. Só médicos e enfermeiros podem remarcar.
 */
public class RescheduleAppointmentUseCase {

    private final AppointmentGateway appointmentGateway;
    private final DoctorGateway doctorGateway;
    private final Clock clock;

    public RescheduleAppointmentUseCase(AppointmentGateway appointmentGateway, DoctorGateway doctorGateway,
                                        Clock clock) {
        this.appointmentGateway = appointmentGateway;
        this.doctorGateway = doctorGateway;
        this.clock = clock;
    }

    public Appointment execute(CurrentUser user, Long appointmentId, Command command) {
        StaffOnly.check(user);
        Appointment current = appointmentGateway.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Consulta " + appointmentId + " não encontrada."));

        Long doctorId = command.doctorId() != null ? command.doctorId() : current.getDoctorId();
        if (!doctorId.equals(current.getDoctorId()) && !doctorGateway.existsById(doctorId)) {
            throw new ResourceNotFoundException("Médico " + doctorId + " não encontrado.");
        }
        LocalDateTime scheduledAt = command.scheduledAt() != null ? command.scheduledAt() : current.getScheduledAt();
        String reason = command.reason() != null ? command.reason() : current.getReason();

        Appointment rescheduled = current.reschedule(doctorId, scheduledAt, reason, clock);
        if (appointmentGateway.doctorHasScheduledAt(rescheduled.getDoctorId(), rescheduled.getScheduledAt(),
                rescheduled.getId())) {
            throw new ScheduleConflictException("O médico já tem uma consulta agendada nesse horário.");
        }
        return appointmentGateway.save(rescheduled);
    }

    /** Campos {@code null} não mudam. */
    public record Command(Long doctorId, LocalDateTime scheduledAt, String reason) {
    }
}
