package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.event.AppointmentEventRecorder;
import com.hospital.scheduling.core.application.event.AppointmentEventType;
import com.hospital.scheduling.support.DirectTransactionRunner;
import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.domain.appointment.AppointmentStatus;
import com.hospital.scheduling.core.domain.exception.DomainValidationException;
import com.hospital.scheduling.core.domain.user.Role;
import com.hospital.scheduling.core.gateway.AppointmentGateway;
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
class ClinicalHistoryUseCasesTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-04T19:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);

    private static final CurrentUser DOCTOR = new CurrentUser(11L, "rafael.schmitt", Role.DOCTOR, null, 2L);
    private static final CurrentUser NURSE = new CurrentUser(12L, "carla.muller", Role.NURSE, null, null);
    private static final CurrentUser PATIENT = new CurrentUser(10L, "mariana.klein", Role.PATIENT, 5L, null);

    private final Appointment earlierToday = Appointment.restore(7L, 5L, 1L, NOW.minusHours(2), "Retorno",
            AppointmentStatus.SCHEDULED, null);
    private final Appointment completed = Appointment.restore(8L, 5L, 1L, NOW.minusDays(3), "Retorno",
            AppointmentStatus.COMPLETED, "Primeira versão.");

    @Mock
    private AppointmentGateway appointmentGateway;

    @Mock
    private AppointmentEventRecorder eventRecorder;

    private CompleteAppointmentUseCase complete;
    private UpdateClinicalNotesUseCase updateNotes;

    @BeforeEach
    void setUp() {
        complete = new CompleteAppointmentUseCase(appointmentGateway, CLOCK, eventRecorder,
                new DirectTransactionRunner());
        updateNotes = new UpdateClinicalNotesUseCase(appointmentGateway);
    }

    @Test
    void qualquerMedicoConcluiAConsultaComAnotacoes() {
        when(appointmentGateway.findById(7L)).thenReturn(Optional.of(earlierToday));
        when(appointmentGateway.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Appointment result = complete.execute(DOCTOR, 7L, "Paciente estável. Retorno em 6 meses.");

        assertThat(result.getStatus()).isEqualTo(AppointmentStatus.COMPLETED);
        assertThat(result.getClinicalNotes()).isEqualTo("Paciente estável. Retorno em 6 meses.");
        verify(eventRecorder).record(eq(AppointmentEventType.COMPLETED), eq(result));
    }

    @Test
    void medicoEditaAsAnotacoes() {
        when(appointmentGateway.findById(8L)).thenReturn(Optional.of(completed));
        when(appointmentGateway.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(updateNotes.execute(DOCTOR, 8L, "Versão corrigida.").getClinicalNotes())
                .isEqualTo("Versão corrigida.");
    }

    @Test
    void enfermeiraEPacienteNaoMexemNoHistoricoClinico() {
        assertThatThrownBy(() -> complete.execute(NURSE, 7L, "Anotações"))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> updateNotes.execute(NURSE, 8L, "Anotações"))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> updateNotes.execute(PATIENT, 8L, "Anotações"))
                .isInstanceOf(ForbiddenOperationException.class);
        verifyNoInteractions(appointmentGateway, eventRecorder);
    }

    @Test
    void naoEditaAnotacoesDeConsultaQueNaoFoiRealizada() {
        when(appointmentGateway.findById(7L)).thenReturn(Optional.of(earlierToday));

        assertThatThrownBy(() -> updateNotes.execute(DOCTOR, 7L, "Anotações"))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void consultaInexistenteNaoEEncontrada() {
        when(appointmentGateway.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> complete.execute(DOCTOR, 99L, "Anotações"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
