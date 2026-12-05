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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RescheduleAndCancelAppointmentUseCaseTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final LocalDateTime NEXT_WEEK = LocalDateTime.now(CLOCK).plusDays(7).withHour(14).withMinute(0);

    private static final CurrentUser NURSE = new CurrentUser(12L, "carla.muller", Role.NURSE, null, null);
    private static final CurrentUser PATIENT = new CurrentUser(10L, "mariana.klein", Role.PATIENT, 5L, null);

    private final Appointment scheduled = Appointment.restore(7L, 5L, 1L, NEXT_WEEK, "Retorno",
            AppointmentStatus.SCHEDULED, null);

    @Mock
    private AppointmentGateway appointmentGateway;

    @Mock
    private DoctorGateway doctorGateway;

    @Mock
    private AppointmentEventRecorder eventRecorder;

    private RescheduleAppointmentUseCase reschedule;
    private CancelAppointmentUseCase cancel;

    @BeforeEach
    void setUp() {
        reschedule = new RescheduleAppointmentUseCase(appointmentGateway, doctorGateway, CLOCK, eventRecorder,
                new DirectTransactionRunner());
        cancel = new CancelAppointmentUseCase(appointmentGateway, eventRecorder, new DirectTransactionRunner());
    }

    @Test
    void remarcaSoOQueFoiInformado() {
        when(appointmentGateway.findById(7L)).thenReturn(Optional.of(scheduled));
        when(appointmentGateway.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Appointment result = reschedule.execute(NURSE, 7L,
                new RescheduleAppointmentUseCase.Command(null, NEXT_WEEK.plusDays(1), null));

        assertThat(result.getScheduledAt()).isEqualTo(NEXT_WEEK.plusDays(1));
        assertThat(result.getDoctorId()).isEqualTo(1L);
        assertThat(result.getReason()).isEqualTo("Retorno");
        verify(eventRecorder).record(eq(AppointmentEventType.RESCHEDULED), eq(result));
    }

    @Test
    void remarcaParaOutroMedico() {
        when(appointmentGateway.findById(7L)).thenReturn(Optional.of(scheduled));
        when(doctorGateway.existsById(2L)).thenReturn(true);
        when(appointmentGateway.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(reschedule.execute(NURSE, 7L, new RescheduleAppointmentUseCase.Command(2L, null, null))
                .getDoctorId()).isEqualTo(2L);
    }

    @Test
    void remarcarConfereOConflitoIgnorandoAPropriaConsulta() {
        when(appointmentGateway.findById(7L)).thenReturn(Optional.of(scheduled));
        when(appointmentGateway.doctorHasScheduledAt(1L, NEXT_WEEK.plusHours(1), 7L)).thenReturn(true);

        assertThatThrownBy(() -> reschedule.execute(NURSE, 7L,
                new RescheduleAppointmentUseCase.Command(null, NEXT_WEEK.plusHours(1), null)))
                .isInstanceOf(ScheduleConflictException.class);
        verifyNoInteractions(eventRecorder);
    }

    @Test
    void remarcarParaMedicoInexistenteNaoEEncontrado() {
        when(appointmentGateway.findById(7L)).thenReturn(Optional.of(scheduled));
        when(doctorGateway.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> reschedule.execute(NURSE, 7L,
                new RescheduleAppointmentUseCase.Command(99L, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void naoRemarcaConsultaCancelada() {
        when(appointmentGateway.findById(7L)).thenReturn(Optional.of(scheduled.cancel()));

        assertThatThrownBy(() -> reschedule.execute(NURSE, 7L,
                new RescheduleAppointmentUseCase.Command(null, NEXT_WEEK.plusDays(1), null)))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void pacienteNaoRemarcaNemCancela() {
        assertThatThrownBy(() -> reschedule.execute(PATIENT, 7L,
                new RescheduleAppointmentUseCase.Command(null, NEXT_WEEK.plusDays(1), null)))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> cancel.execute(PATIENT, 7L)).isInstanceOf(ForbiddenOperationException.class);
        verifyNoInteractions(appointmentGateway);
    }

    @Test
    void cancelaConsultaAgendada() {
        when(appointmentGateway.findById(7L)).thenReturn(Optional.of(scheduled));
        when(appointmentGateway.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Appointment result = cancel.execute(NURSE, 7L);

        assertThat(result.getStatus()).isEqualTo(AppointmentStatus.CANCELLED);
        verify(eventRecorder).record(eq(AppointmentEventType.CANCELLED), eq(result));
    }

    @Test
    void cancelarConsultaInexistenteNaoEEncontrado() {
        when(appointmentGateway.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cancel.execute(NURSE, 99L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
