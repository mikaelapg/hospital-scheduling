package com.hospital.notification.core.application;

import com.hospital.notification.core.domain.AppointmentEvent;
import com.hospital.notification.core.domain.AppointmentEventType;
import com.hospital.notification.core.domain.AppointmentReminder;
import com.hospital.notification.core.domain.Notification;
import com.hospital.notification.core.domain.NotificationKind;
import com.hospital.notification.core.domain.NotificationStatus;
import com.hospital.notification.core.domain.ReminderStatus;
import com.hospital.notification.core.gateway.NotificationGateway;
import com.hospital.notification.core.gateway.NotificationSender;
import com.hospital.notification.core.gateway.ReminderGateway;
import com.hospital.notification.core.gateway.TransactionRunner;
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
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QueueAndDispatchNotificationsUseCaseTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-14T18:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);

    private static final TransactionRunner DIRECT = new TransactionRunner() {
        @Override
        public <T> T inTransaction(Supplier<T> work) {
            return work.get();
        }
    };

    @Mock
    private ReminderGateway reminderGateway;

    @Mock
    private NotificationGateway notificationGateway;

    @Mock
    private NotificationSender sender;

    private static AppointmentReminder dueReminder() {
        return AppointmentReminder.pendingFor(new AppointmentEvent(UUID.randomUUID(), AppointmentEventType.SCHEDULED,
                7L, 5L, "Mariana Klein", "mariana.klein@email.com", 1L, "Dra. Helena Becker", "Cardiologia",
                NOW.plusHours(20), "Retorno", OffsetDateTime.now(CLOCK).minusDays(5)), Duration.ofHours(24));
    }

    private static Notification pendingNotification(int attempts) {
        return new Notification(1L, 7L, NotificationKind.REMINDER, "mariana.klein@email.com", "Lembrete",
                "Texto", NotificationStatus.PENDING, attempts, null, NOW.minusMinutes(5), null);
    }

    @Test
    void lembreteNaHoraVaiParaAFilaEFicaMarcadoComoEnviado() {
        when(reminderGateway.findDue(NOW, 50)).thenReturn(List.of(dueReminder()));

        int queued = new QueueDueRemindersUseCase(reminderGateway, notificationGateway, DIRECT, CLOCK, 50).execute();

        assertThat(queued).isEqualTo(1);
        ArgumentCaptor<Notification> notification = ArgumentCaptor.forClass(Notification.class);
        verify(notificationGateway).save(notification.capture());
        assertThat(notification.getValue().getKind()).isEqualTo(NotificationKind.REMINDER);
        assertThat(notification.getValue().getSubject()).startsWith("Lembrete: consulta em ");
        ArgumentCaptor<AppointmentReminder> reminder = ArgumentCaptor.forClass(AppointmentReminder.class);
        verify(reminderGateway).save(reminder.capture());
        assertThat(reminder.getValue().getStatus()).isEqualTo(ReminderStatus.SENT);
        assertThat(reminder.getValue().getSentAt()).isEqualTo(NOW);
    }

    @Test
    void despachaOsPendentesEMarcaComoEnviados() {
        when(notificationGateway.findPending(20)).thenReturn(List.of(pendingNotification(0)));

        var result = new DispatchNotificationsUseCase(notificationGateway, sender, CLOCK, 20, 5).execute();

        assertThat(result).isEqualTo(new DispatchNotificationsUseCase.Result(1, 0));
        verify(sender).send("mariana.klein@email.com", "Lembrete", "Texto");
        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationGateway).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(saved.getValue().getSentAt()).isEqualTo(NOW);
    }

    @Test
    void falhaDeEnvioMantemPendenteAteEsgotarAsTentativas() {
        when(notificationGateway.findPending(20)).thenReturn(List.of(pendingNotification(0), pendingNotification(4)));
        doThrow(new IllegalStateException("SMTP fora do ar")).when(sender).send(any(), any(), any());

        var result = new DispatchNotificationsUseCase(notificationGateway, sender, CLOCK, 20, 5).execute();

        assertThat(result).isEqualTo(new DispatchNotificationsUseCase.Result(0, 2));
        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationGateway, times(2)).save(saved.capture());
        assertThat(saved.getAllValues().get(0).getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(saved.getAllValues().get(0).getAttempts()).isEqualTo(1);
        assertThat(saved.getAllValues().get(0).getLastError()).isEqualTo("SMTP fora do ar");
        assertThat(saved.getAllValues().get(1).getStatus()).isEqualTo(NotificationStatus.FAILED);
    }
}
