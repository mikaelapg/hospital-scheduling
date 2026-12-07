package com.hospital.notification.core.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationMessagesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 6, 22, 0);

    private static AppointmentReminder reminder(String email, String reason) {
        return AppointmentReminder.pendingFor(new AppointmentEvent(UUID.randomUUID(), AppointmentEventType.SCHEDULED,
                7L, 5L, "Mariana Klein", email, 1L, "Dra. Helena Becker", "Cardiologia",
                LocalDateTime.of(2026, 12, 15, 14, 30), reason, OffsetDateTime.now()), Duration.ofHours(24));
    }

    @Test
    void lembreteTemDataEmFormatoBrasileiroMedicoEspecialidadeEPrimeiroNome() {
        Notification n = NotificationMessages.build(NotificationKind.REMINDER, reminder("mariana.klein@email.com",
                "Retorno"), NOW).orElseThrow();

        assertThat(n.getSubject()).isEqualTo("Lembrete: consulta em 15/12/2026 às 14:30");
        assertThat(n.getBody())
                .startsWith("Olá, Mariana!")
                .contains("Dra. Helena Becker (Cardiologia)")
                .contains("Motivo: Retorno.");
        assertThat(n.getRecipient()).isEqualTo("mariana.klein@email.com");
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(n.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void cadaTipoTemOProprioAssunto() {
        AppointmentReminder r = reminder("mariana.klein@email.com", null);

        assertThat(NotificationMessages.build(NotificationKind.CONFIRMATION, r, NOW).orElseThrow().getSubject())
                .isEqualTo("Consulta agendada para 15/12/2026 às 14:30");
        assertThat(NotificationMessages.build(NotificationKind.RESCHEDULE, r, NOW).orElseThrow().getSubject())
                .isEqualTo("Consulta remarcada para 15/12/2026 às 14:30");
        assertThat(NotificationMessages.build(NotificationKind.CANCELLATION, r, NOW).orElseThrow().getSubject())
                .isEqualTo("Consulta de 15/12/2026 às 14:30 cancelada");
    }

    @Test
    void semMotivoNaoMostraALinhaDeMotivo() {
        assertThat(NotificationMessages.build(NotificationKind.REMINDER, reminder("a@b.com", " "), NOW)
                .orElseThrow().getBody()).doesNotContain("Motivo");
    }

    @Test
    void pacienteSemEmailNaoGeraAviso() {
        assertThat(NotificationMessages.build(NotificationKind.REMINDER, reminder(null, null), NOW)).isEmpty();
    }
}
