package com.hospital.notification.core.application;

import com.hospital.notification.core.application.HandleAppointmentEventUseCase.Outcome;
import com.hospital.notification.core.domain.AppointmentEvent;
import com.hospital.notification.core.domain.AppointmentEventType;
import com.hospital.notification.core.domain.AppointmentReminder;
import com.hospital.notification.core.domain.Notification;
import com.hospital.notification.core.domain.NotificationKind;
import com.hospital.notification.core.domain.ReminderStatus;
import com.hospital.notification.core.gateway.NotificationGateway;
import com.hospital.notification.core.gateway.ProcessedEventGateway;
import com.hospital.notification.core.gateway.ReminderGateway;
import com.hospital.notification.core.gateway.TransactionRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HandleAppointmentEventUseCaseTest {

    private static final Duration ADVANCE = Duration.ofHours(24);
    private static final LocalDateTime CONSULTATION = LocalDateTime.of(2026, 12, 15, 14, 30);
    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 5, 16, 0, 0, 0, ZoneOffset.ofHours(-3));
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T19:00:00Z"), ZoneId.of("America/Sao_Paulo"));

    private static final TransactionRunner DIRECT = new TransactionRunner() {
        @Override
        public <T> T inTransaction(Supplier<T> work) {
            return work.get();
        }
    };

    @Mock
    private ReminderGateway reminderGateway;

    @Mock
    private ProcessedEventGateway processedEventGateway;

    @Mock
    private NotificationGateway notificationGateway;

    private HandleAppointmentEventUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new HandleAppointmentEventUseCase(reminderGateway, processedEventGateway, notificationGateway, DIRECT,
                ADVANCE, CLOCK);
        // O gateway devolve o lembrete que recebeu, como o banco faria.
        org.mockito.Mockito.lenient().when(reminderGateway.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static AppointmentEvent event(AppointmentEventType type, LocalDateTime scheduledAt, OffsetDateTime at) {
        return new AppointmentEvent(UUID.randomUUID(), type, 7L, 5L, "Mariana Klein", "mariana.klein@email.com",
                1L, "Dra. Helena Becker", "Cardiologia", scheduledAt, "Retorno", at);
    }

    private Notification queuedNotification() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationGateway).save(captor.capture());
        return captor.getValue();
    }

    private AppointmentReminder savedReminder() {
        ArgumentCaptor<AppointmentReminder> captor = ArgumentCaptor.forClass(AppointmentReminder.class);
        verify(reminderGateway).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void consultaAgendadaGeraLembretePendente24HorasAntes() {
        AppointmentEvent scheduled = event(AppointmentEventType.SCHEDULED, CONSULTATION, T0);
        when(processedEventGateway.markProcessed(scheduled.eventId())).thenReturn(true);
        when(reminderGateway.findByAppointmentId(7L)).thenReturn(Optional.empty());

        assertThat(useCase.execute(scheduled)).isEqualTo(Outcome.APPLIED);

        AppointmentReminder reminder = savedReminder();
        assertThat(reminder.getStatus()).isEqualTo(ReminderStatus.PENDING);
        assertThat(reminder.getRemindAt()).isEqualTo(LocalDateTime.of(2026, 12, 14, 14, 30));
        assertThat(reminder.getPatientEmail()).isEqualTo("mariana.klein@email.com");
        assertThat(reminder.getDoctorName()).isEqualTo("Dra. Helena Becker");

        Notification confirmation = queuedNotification();
        assertThat(confirmation.getKind()).isEqualTo(NotificationKind.CONFIRMATION);
        assertThat(confirmation.getRecipient()).isEqualTo("mariana.klein@email.com");
        assertThat(confirmation.getSubject()).contains("15/12/2026 às 14:30");
    }

    @Test
    void remarcarMoveOLembreteMesmoQueEleJaTenhaSaido() {
        AppointmentEvent rescheduled = event(AppointmentEventType.RESCHEDULED, CONSULTATION.plusDays(3), T0.plusHours(1));
        AppointmentReminder alreadySent = AppointmentReminder
                .pendingFor(event(AppointmentEventType.SCHEDULED, CONSULTATION, T0), ADVANCE)
                .markSent(LocalDateTime.of(2026, 12, 14, 14, 30));
        when(processedEventGateway.markProcessed(rescheduled.eventId())).thenReturn(true);
        when(reminderGateway.findByAppointmentId(7L)).thenReturn(Optional.of(alreadySent));

        assertThat(useCase.execute(rescheduled)).isEqualTo(Outcome.APPLIED);

        AppointmentReminder reminder = savedReminder();
        assertThat(reminder.getStatus()).isEqualTo(ReminderStatus.PENDING);
        assertThat(reminder.getScheduledAt()).isEqualTo(CONSULTATION.plusDays(3));
        assertThat(reminder.getRemindAt()).isEqualTo(CONSULTATION.plusDays(2));
        assertThat(reminder.getSentAt()).isNull();
        assertThat(queuedNotification().getKind()).isEqualTo(NotificationKind.RESCHEDULE);
    }

    @Test
    void cancelarCancelaOLembrete() {
        AppointmentEvent cancelled = event(AppointmentEventType.CANCELLED, CONSULTATION, T0.plusHours(1));
        when(processedEventGateway.markProcessed(cancelled.eventId())).thenReturn(true);
        when(reminderGateway.findByAppointmentId(7L)).thenReturn(Optional.of(
                AppointmentReminder.pendingFor(event(AppointmentEventType.SCHEDULED, CONSULTATION, T0), ADVANCE)));

        useCase.execute(cancelled);

        assertThat(savedReminder().getStatus()).isEqualTo(ReminderStatus.CANCELLED);
        assertThat(queuedNotification().getKind()).isEqualTo(NotificationKind.CANCELLATION);
    }

    @Test
    void consultaRealizadaDispensaOLembrete() {
        AppointmentEvent completed = event(AppointmentEventType.COMPLETED, CONSULTATION, T0.plusHours(1));
        when(processedEventGateway.markProcessed(completed.eventId())).thenReturn(true);
        when(reminderGateway.findByAppointmentId(7L)).thenReturn(Optional.empty());

        useCase.execute(completed);

        assertThat(savedReminder().getStatus()).isEqualTo(ReminderStatus.SKIPPED);
        verifyNoInteractions(notificationGateway);
    }

    @Test
    void mensagemRepetidaNaoMudaNada() {
        AppointmentEvent scheduled = event(AppointmentEventType.SCHEDULED, CONSULTATION, T0);
        when(processedEventGateway.markProcessed(scheduled.eventId())).thenReturn(false);

        assertThat(useCase.execute(scheduled)).isEqualTo(Outcome.DUPLICATE);
        verify(reminderGateway, never()).findByAppointmentId(any());
        verify(reminderGateway, never()).save(any());
        verifyNoInteractions(notificationGateway);
    }

    @Test
    void eventoAtrasadoNaoDesfazUmCancelamentoMaisNovo() {
        AppointmentEvent lateScheduled = event(AppointmentEventType.SCHEDULED, CONSULTATION, T0);
        when(processedEventGateway.markProcessed(lateScheduled.eventId())).thenReturn(true);
        when(reminderGateway.findByAppointmentId(7L)).thenReturn(Optional.of(AppointmentReminder.closedFor(
                event(AppointmentEventType.CANCELLED, CONSULTATION, T0.plusHours(2)), ADVANCE,
                ReminderStatus.CANCELLED)));

        assertThat(useCase.execute(lateScheduled)).isEqualTo(Outcome.OUTDATED);
        verify(reminderGateway, never()).save(any());
        verifyNoInteractions(notificationGateway);
    }

    @Test
    void eventoSemDadosEssenciaisEInvalido() {
        AppointmentEvent broken = new AppointmentEvent(UUID.randomUUID(), AppointmentEventType.SCHEDULED, null,
                5L, "Mariana Klein", "mariana.klein@email.com", 1L, "Dra. Helena Becker", "Cardiologia",
                CONSULTATION, null, T0);

        assertThatThrownBy(() -> useCase.execute(broken)).isInstanceOf(InvalidEventException.class);
        verify(reminderGateway, never()).save(any());
        verifyNoInteractions(processedEventGateway, notificationGateway);
    }
}
