package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.event.AppointmentEventRecorder;
import com.hospital.scheduling.core.application.event.AppointmentEventType;
import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.exception.ScheduleConflictException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.gateway.AppointmentGateway;
import com.hospital.scheduling.core.gateway.TransactionRunner;
import com.hospital.scheduling.core.gateway.DoctorGateway;
import com.hospital.scheduling.core.gateway.PatientGateway;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Agenda uma consulta. Só médicos e enfermeiros podem agendar.
 * <p>
 * O conflito de horário é conferido aqui, para dar uma mensagem clara, e também pelo índice
 * único do banco, que segura duas requisições simultâneas para o mesmo horário.
 * <p>
 * A consulta e o evento {@code SCHEDULED} (que avisa o serviço de notificações) são gravados
 * na mesma transação.
 */
public class ScheduleAppointmentUseCase {

    private final AppointmentGateway appointmentGateway;
    private final PatientGateway patientGateway;
    private final DoctorGateway doctorGateway;
    private final Clock clock;
    private final AppointmentEventRecorder eventRecorder;
    private final TransactionRunner transactionRunner;

    public ScheduleAppointmentUseCase(AppointmentGateway appointmentGateway, PatientGateway patientGateway,
                                      DoctorGateway doctorGateway, Clock clock,
                                      AppointmentEventRecorder eventRecorder, TransactionRunner transactionRunner) {
        this.appointmentGateway = appointmentGateway;
        this.patientGateway = patientGateway;
        this.doctorGateway = doctorGateway;
        this.clock = clock;
        this.eventRecorder = eventRecorder;
        this.transactionRunner = transactionRunner;
    }

    public Appointment execute(CurrentUser user, Command command) {
        StaffOnly.check(user);
        if (command.patientId() == null || !patientGateway.existsById(command.patientId())) {
            throw new ResourceNotFoundException("Paciente " + command.patientId() + " não encontrado.");
        }
        if (command.doctorId() == null || !doctorGateway.existsById(command.doctorId())) {
            throw new ResourceNotFoundException("Médico " + command.doctorId() + " não encontrado.");
        }
        Appointment appointment = Appointment.schedule(command.patientId(), command.doctorId(),
                command.scheduledAt(), command.reason(), clock);
        if (appointmentGateway.doctorHasScheduledAt(appointment.getDoctorId(), appointment.getScheduledAt(), null)) {
            throw new ScheduleConflictException("O médico já tem uma consulta agendada nesse horário.");
        }
        return transactionRunner.inTransaction(() -> {
            Appointment saved = appointmentGateway.save(appointment);
            eventRecorder.record(AppointmentEventType.SCHEDULED, saved);
            return saved;
        });
    }

    public record Command(Long patientId, Long doctorId, LocalDateTime scheduledAt, String reason) {
    }
}
