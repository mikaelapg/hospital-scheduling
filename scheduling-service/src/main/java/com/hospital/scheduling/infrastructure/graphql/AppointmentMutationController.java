package com.hospital.scheduling.infrastructure.graphql;

import com.hospital.scheduling.core.application.appointment.CancelAppointmentUseCase;
import com.hospital.scheduling.core.application.appointment.RescheduleAppointmentUseCase;
import com.hospital.scheduling.core.application.appointment.ScheduleAppointmentUseCase;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.infrastructure.security.AuthenticatedUser;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;

/**
 * Mutations de agenda.
 * <p>
 * O {@code @PreAuthorize} é a primeira barreira: um paciente é barrado antes de qualquer
 * consulta ao banco. Os casos de uso conferem a mesma regra de novo, para que ela valha
 * qualquer que seja a porta de entrada.
 */
@Controller
@PreAuthorize("hasAnyRole('DOCTOR', 'NURSE')")
public class AppointmentMutationController {

    private final ScheduleAppointmentUseCase scheduleAppointment;
    private final RescheduleAppointmentUseCase rescheduleAppointment;
    private final CancelAppointmentUseCase cancelAppointment;

    public AppointmentMutationController(ScheduleAppointmentUseCase scheduleAppointment,
                                         RescheduleAppointmentUseCase rescheduleAppointment,
                                         CancelAppointmentUseCase cancelAppointment) {
        this.scheduleAppointment = scheduleAppointment;
        this.rescheduleAppointment = rescheduleAppointment;
        this.cancelAppointment = cancelAppointment;
    }

    @MutationMapping
    public Appointment scheduleAppointment(@AuthenticationPrincipal AuthenticatedUser user,
                                           @Argument ScheduleAppointmentInput input) {
        return scheduleAppointment.execute(user.toCurrentUser(), new ScheduleAppointmentUseCase.Command(
                input.patientId(), input.doctorId(), DateTimeArgument.parse(input.scheduledAt()), input.reason()));
    }

    @MutationMapping
    public Appointment rescheduleAppointment(@AuthenticationPrincipal AuthenticatedUser user,
                                             @Argument Long id, @Argument RescheduleAppointmentInput input) {
        return rescheduleAppointment.execute(user.toCurrentUser(), id, new RescheduleAppointmentUseCase.Command(
                input.doctorId(), DateTimeArgument.parse(input.scheduledAt()), input.reason()));
    }

    @MutationMapping
    public Appointment cancelAppointment(@AuthenticationPrincipal AuthenticatedUser user, @Argument Long id) {
        return cancelAppointment.execute(user.toCurrentUser(), id);
    }

    public record ScheduleAppointmentInput(Long patientId, Long doctorId, String scheduledAt, String reason) {
    }

    public record RescheduleAppointmentInput(Long doctorId, String scheduledAt, String reason) {
    }
}
