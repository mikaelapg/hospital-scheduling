package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.domain.exception.DomainValidationException;
import com.hospital.scheduling.core.gateway.AppointmentGateway;
import com.hospital.scheduling.core.gateway.PatientGateway;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Histórico de consultas de um paciente.
 * <ul>
 *   <li>Paciente: vê só as próprias consultas. Pode omitir o paciente (vale o da conta); se
 *       informar outro, recebe acesso negado.</li>
 *   <li>Médico e enfermeiro: veem o histórico de qualquer paciente, que precisa ser informado.</li>
 * </ul>
 */
public class ListPatientAppointmentsUseCase {

    private final AppointmentGateway appointmentGateway;
    private final PatientGateway patientGateway;
    private final Clock clock;

    public ListPatientAppointmentsUseCase(AppointmentGateway appointmentGateway, PatientGateway patientGateway,
                                          Clock clock) {
        this.appointmentGateway = appointmentGateway;
        this.patientGateway = patientGateway;
        this.clock = clock;
    }

    /**
     * @param patientId paciente cujo histórico se quer ver; pode ser {@code null} para um paciente
     * @param filter    recorte do histórico; {@code null} equivale a {@link AppointmentFilter#ALL}
     * @return consultas em ordem de data, da mais antiga para a mais recente
     */
    public List<Appointment> execute(CurrentUser user, Long patientId, AppointmentFilter filter) {
        Long target = resolvePatient(user, patientId);
        LocalDateTime now = LocalDateTime.now(clock);
        return switch (filter == null ? AppointmentFilter.ALL : filter) {
            case ALL -> appointmentGateway.findByPatientId(target);
            case UPCOMING -> appointmentGateway.findUpcomingByPatientId(target, now);
            case PAST -> appointmentGateway.findByPatientId(target).stream()
                    .filter(appointment -> !appointment.getScheduledAt().isAfter(now))
                    .toList();
        };
    }

    private Long resolvePatient(CurrentUser user, Long patientId) {
        if (user.isPatient()) {
            if (patientId != null && !patientId.equals(user.patientId())) {
                throw new ForbiddenOperationException("Pacientes só podem ver as próprias consultas.");
            }
            return user.patientId();
        }
        if (patientId == null) {
            throw new DomainValidationException("Informe o paciente cujo histórico deseja ver.");
        }
        if (!patientGateway.existsById(patientId)) {
            throw new ResourceNotFoundException("Paciente " + patientId + " não encontrado.");
        }
        return patientId;
    }
}
