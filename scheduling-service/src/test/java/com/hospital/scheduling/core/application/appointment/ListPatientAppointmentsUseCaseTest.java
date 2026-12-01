package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.domain.appointment.AppointmentStatus;
import com.hospital.scheduling.core.domain.exception.DomainValidationException;
import com.hospital.scheduling.core.domain.user.Role;
import com.hospital.scheduling.core.gateway.AppointmentGateway;
import com.hospital.scheduling.core.gateway.PatientGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListPatientAppointmentsUseCaseTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);
    private static final Long MARIANA = 5L;
    private static final Long LUCAS = 6L;

    private static final CurrentUser PATIENT_MARIANA = new CurrentUser(10L, "mariana.klein", Role.PATIENT, MARIANA, null);
    private static final CurrentUser DOCTOR = new CurrentUser(11L, "helena.becker", Role.DOCTOR, null, 1L);
    private static final CurrentUser NURSE = new CurrentUser(12L, "carla.muller", Role.NURSE, null, null);

    private final Appointment past = Appointment.restore(1L, MARIANA, 1L, NOW.minusDays(10), null,
            AppointmentStatus.COMPLETED, "Exames normais.");
    private final Appointment cancelledPast = Appointment.restore(2L, MARIANA, 1L, NOW.minusDays(2), null,
            AppointmentStatus.CANCELLED, null);
    private final Appointment upcoming = Appointment.restore(3L, MARIANA, 1L, NOW.plusDays(4), null,
            AppointmentStatus.SCHEDULED, null);

    @Mock
    private AppointmentGateway appointmentGateway;

    @Mock
    private PatientGateway patientGateway;

    private ListPatientAppointmentsUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new ListPatientAppointmentsUseCase(appointmentGateway, patientGateway, CLOCK);
    }

    @Test
    void pacienteSemInformarIdVeAsProprias() {
        when(appointmentGateway.findByPatientId(MARIANA)).thenReturn(List.of(past, cancelledPast, upcoming));

        assertThat(useCase.execute(PATIENT_MARIANA, null, null)).containsExactly(past, cancelledPast, upcoming);
        verifyNoInteractions(patientGateway);
    }

    @Test
    void pacientePodeInformarOProprioId() {
        when(appointmentGateway.findByPatientId(MARIANA)).thenReturn(List.of(past));

        assertThat(useCase.execute(PATIENT_MARIANA, MARIANA, AppointmentFilter.ALL)).containsExactly(past);
    }

    @Test
    void pacienteNaoVeConsultasDeOutroPaciente() {
        assertThatThrownBy(() -> useCase.execute(PATIENT_MARIANA, LUCAS, null))
                .isInstanceOf(ForbiddenOperationException.class);
        verifyNoInteractions(appointmentGateway);
    }

    @Test
    void filtroDeFuturasUsaOHorarioAtual() {
        when(appointmentGateway.findUpcomingByPatientId(MARIANA, NOW)).thenReturn(List.of(upcoming));

        assertThat(useCase.execute(PATIENT_MARIANA, null, AppointmentFilter.UPCOMING)).containsExactly(upcoming);
    }

    @Test
    void filtroDePassadasTrazAsQueJaPassaramEmQualquerSituacao() {
        when(appointmentGateway.findByPatientId(MARIANA)).thenReturn(List.of(past, cancelledPast, upcoming));

        assertThat(useCase.execute(PATIENT_MARIANA, null, AppointmentFilter.PAST)).containsExactly(past, cancelledPast);
    }

    @Test
    void medicoVeOHistoricoDeQualquerPaciente() {
        when(patientGateway.existsById(MARIANA)).thenReturn(true);
        when(appointmentGateway.findByPatientId(MARIANA)).thenReturn(List.of(past, upcoming));

        assertThat(useCase.execute(DOCTOR, MARIANA, null)).containsExactly(past, upcoming);
    }

    @Test
    void enfermeiroVeOHistoricoDeQualquerPaciente() {
        when(patientGateway.existsById(MARIANA)).thenReturn(true);
        when(appointmentGateway.findUpcomingByPatientId(MARIANA, NOW)).thenReturn(List.of(upcoming));

        assertThat(useCase.execute(NURSE, MARIANA, AppointmentFilter.UPCOMING)).containsExactly(upcoming);
    }

    @Test
    void equipePrecisaInformarOPaciente() {
        assertThatThrownBy(() -> useCase.execute(DOCTOR, null, null))
                .isInstanceOf(DomainValidationException.class)
                .hasMessageContaining("paciente");
    }

    @Test
    void pacienteInexistenteNaoEEncontrado() {
        when(patientGateway.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(NURSE, 99L, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
