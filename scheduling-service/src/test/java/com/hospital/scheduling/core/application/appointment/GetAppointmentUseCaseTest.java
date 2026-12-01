package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.domain.appointment.AppointmentStatus;
import com.hospital.scheduling.core.domain.user.Role;
import com.hospital.scheduling.core.gateway.AppointmentGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetAppointmentUseCaseTest {

    private final Appointment marianaAppointment = Appointment.restore(1L, 5L, 2L,
            LocalDateTime.of(2026, 12, 10, 14, 0), "Retorno", AppointmentStatus.SCHEDULED, null);

    @Mock
    private AppointmentGateway appointmentGateway;

    @InjectMocks
    private GetAppointmentUseCase useCase;

    @Test
    void pacienteVeAPropriaConsulta() {
        when(appointmentGateway.findById(1L)).thenReturn(Optional.of(marianaAppointment));

        CurrentUser mariana = new CurrentUser(10L, "mariana.klein", Role.PATIENT, 5L, null);

        assertThat(useCase.execute(mariana, 1L)).isEqualTo(marianaAppointment);
    }

    @Test
    void pacienteNaoVeConsultaDeOutro() {
        when(appointmentGateway.findById(1L)).thenReturn(Optional.of(marianaAppointment));

        CurrentUser lucas = new CurrentUser(13L, "lucas.hoffmann", Role.PATIENT, 6L, null);

        assertThatThrownBy(() -> useCase.execute(lucas, 1L)).isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void equipeVeQualquerConsulta() {
        when(appointmentGateway.findById(1L)).thenReturn(Optional.of(marianaAppointment));

        CurrentUser nurse = new CurrentUser(12L, "carla.muller", Role.NURSE, null, null);

        assertThat(useCase.execute(nurse, 1L)).isEqualTo(marianaAppointment);
    }

    @Test
    void consultaInexistenteNaoEEncontrada() {
        when(appointmentGateway.findById(99L)).thenReturn(Optional.empty());

        CurrentUser nurse = new CurrentUser(12L, "carla.muller", Role.NURSE, null, null);

        assertThatThrownBy(() -> useCase.execute(nurse, 99L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
