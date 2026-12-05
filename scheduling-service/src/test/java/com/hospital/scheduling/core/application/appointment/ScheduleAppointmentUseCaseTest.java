package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.event.AppointmentEventRecorder;
import com.hospital.scheduling.core.application.event.AppointmentEventType;
import com.hospital.scheduling.support.DirectTransactionRunner;
import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.exception.ScheduleConflictException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.domain.appointment.AppointmentStatus;
import com.hospital.scheduling.core.domain.exception.DomainValidationException;
import com.hospital.scheduling.core.domain.user.Role;
import com.hospital.scheduling.core.gateway.AppointmentGateway;
import com.hospital.scheduling.core.gateway.DoctorGateway;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScheduleAppointmentUseCaseTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final LocalDateTime NEXT_WEEK = LocalDateTime.now(CLOCK).plusDays(7).withHour(14).withMinute(0);

    private static final CurrentUser NURSE = new CurrentUser(12L, "carla.muller", Role.NURSE, null, null);
    private static final CurrentUser DOCTOR = new CurrentUser(11L, "helena.becker", Role.DOCTOR, null, 1L);
    private static final CurrentUser PATIENT = new CurrentUser(10L, "mariana.klein", Role.PATIENT, 5L, null);

    @Mock
    private AppointmentGateway appointmentGateway;

    @Mock
    private PatientGateway patientGateway;

    @Mock
    private DoctorGateway doctorGateway;

    @Mock
    private AppointmentEventRecorder eventRecorder;

    private ScheduleAppointmentUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new ScheduleAppointmentUseCase(appointmentGateway, patientGateway, doctorGateway, CLOCK,
                eventRecorder, new DirectTransactionRunner());
    }

    private void patientAndDoctorExist() {
        when(patientGateway.existsById(5L)).thenReturn(true);
        when(doctorGateway.existsById(1L)).thenReturn(true);
    }

    @Test
    void enfermeiraAgendaConsulta() {
        patientAndDoctorExist();
        when(appointmentGateway.doctorHasScheduledAt(1L, NEXT_WEEK, null)).thenReturn(false);
        when(appointmentGateway.save(any())).thenAnswer(invocation -> {
            Appointment a = invocation.getArgument(0);
            return Appointment.restore(100L, a.getPatientId(), a.getDoctorId(), a.getScheduledAt(), a.getReason(),
                    a.getStatus(), null);
        });

        Appointment saved = useCase.execute(NURSE,
                new ScheduleAppointmentUseCase.Command(5L, 1L, NEXT_WEEK, "Retorno"));

        assertThat(saved.getId()).isEqualTo(100L);
        assertThat(saved.getStatus()).isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(saved.getScheduledAt()).isEqualTo(NEXT_WEEK);
        verify(eventRecorder).record(eq(AppointmentEventType.SCHEDULED), eq(saved));
    }

    @Test
    void medicoTambemAgenda() {
        patientAndDoctorExist();
        when(appointmentGateway.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(useCase.execute(DOCTOR, new ScheduleAppointmentUseCase.Command(5L, 1L, NEXT_WEEK, null)))
                .isNotNull();
    }

    @Test
    void pacienteNaoAgenda() {
        assertThatThrownBy(() -> useCase.execute(PATIENT,
                new ScheduleAppointmentUseCase.Command(5L, 1L, NEXT_WEEK, null)))
                .isInstanceOf(ForbiddenOperationException.class);
        verifyNoInteractions(appointmentGateway, patientGateway, doctorGateway, eventRecorder);
    }

    @Test
    void pacienteOuMedicoInexistenteNaoEEncontrado() {
        when(patientGateway.existsById(99L)).thenReturn(false);
        assertThatThrownBy(() -> useCase.execute(NURSE,
                new ScheduleAppointmentUseCase.Command(99L, 1L, NEXT_WEEK, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Paciente");

        when(patientGateway.existsById(5L)).thenReturn(true);
        when(doctorGateway.existsById(98L)).thenReturn(false);
        assertThatThrownBy(() -> useCase.execute(NURSE,
                new ScheduleAppointmentUseCase.Command(5L, 98L, NEXT_WEEK, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Médico");
    }

    @Test
    void horarioOcupadoDoMedicoEConflito() {
        patientAndDoctorExist();
        when(appointmentGateway.doctorHasScheduledAt(1L, NEXT_WEEK, null)).thenReturn(true);

        assertThatThrownBy(() -> useCase.execute(NURSE,
                new ScheduleAppointmentUseCase.Command(5L, 1L, NEXT_WEEK, null)))
                .isInstanceOf(ScheduleConflictException.class);
        verify(appointmentGateway, never()).save(any());
        verifyNoInteractions(eventRecorder);
    }

    @Test
    void dataNoPassadoEInvalida() {
        patientAndDoctorExist();

        assertThatThrownBy(() -> useCase.execute(NURSE,
                new ScheduleAppointmentUseCase.Command(5L, 1L, LocalDateTime.now(CLOCK).minusDays(1), null)))
                .isInstanceOf(DomainValidationException.class);
    }
}
