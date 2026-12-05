package com.hospital.notification.infrastructure.messaging;

import com.hospital.notification.support.IntegrationTestContainersConfig;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Publica eventos no exchange {@code hospital.appointments}, do jeito que o serviço de
 * agendamento publica, e confere o que o serviço de notificações fez com eles no banco.
 * As novas tentativas ficam curtas aqui, para o teste da DLQ não demorar.
 */
@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.retry.initial-interval=50ms",
        "spring.rabbitmq.listener.simple.retry.max-interval=100ms"
})
@Import(IntegrationTestContainersConfig.class)
class AppointmentEventListenerIntegrationTest {

    private static final String EXCHANGE = "hospital.appointments";
    private static final String DLQ = "notification.appointments.dlq";

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private JdbcTemplate jdbc;

    private static long newAppointmentId() {
        return ThreadLocalRandom.current().nextLong(1_000_000, 9_000_000);
    }

    private static String eventJson(UUID eventId, String type, long appointmentId, String scheduledAt,
                                    String occurredAt) {
        return """
                {"eventId":"%s","type":"%s","appointmentId":%d,"patientId":5,
                 "patientName":"Mariana Klein","patientEmail":"mariana.klein@email.com",
                 "doctorId":1,"doctorName":"Dra. Helena Becker","doctorSpecialty":"Cardiologia",
                 "scheduledAt":"%s","reason":"Retorno","occurredAt":"%s"}
                """.formatted(eventId, type, appointmentId, scheduledAt, occurredAt);
    }

    private void publish(String routingKey, String json) {
        Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding("UTF-8")
                .build();
        rabbitTemplate.send(EXCHANGE, routingKey, message);
    }

    /** Espera a condição ficar verdadeira, por até 10 segundos. */
    private static <T> T await(Supplier<T> value, java.util.function.Predicate<T> condition) throws InterruptedException {
        T current = value.get();
        for (int i = 0; i < 100 && !condition.test(current); i++) {
            Thread.sleep(100);
            current = value.get();
        }
        return current;
    }

    private Map<String, Object> reminder(long appointmentId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM appointment_reminders WHERE appointment_id = ?", appointmentId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private String status(long appointmentId) {
        Map<String, Object> row = reminder(appointmentId);
        return row == null ? null : (String) row.get("status");
    }

    @Test
    void consultaAgendadaGeraLembretePendente24HorasAntes() throws Exception {
        long id = newAppointmentId();
        publish("appointment.scheduled",
                eventJson(UUID.randomUUID(), "SCHEDULED", id, "2026-12-20T14:30:00", "2026-12-05T16:00:00-03:00"));

        assertThat(await(() -> status(id), "PENDING"::equals)).isEqualTo("PENDING");
        Map<String, Object> row = reminder(id);
        assertThat(row.get("remind_at")).hasToString("2026-12-19 14:30:00.0");
        assertThat(row.get("patient_email")).isEqualTo("mariana.klein@email.com");
        assertThat(row.get("doctor_name")).isEqualTo("Dra. Helena Becker");
    }

    @Test
    void cancelamentoCancelaOLembrete() throws Exception {
        long id = newAppointmentId();
        publish("appointment.scheduled",
                eventJson(UUID.randomUUID(), "SCHEDULED", id, "2026-12-20T14:30:00", "2026-12-05T16:00:00-03:00"));
        await(() -> status(id), "PENDING"::equals);

        publish("appointment.cancelled",
                eventJson(UUID.randomUUID(), "CANCELLED", id, "2026-12-20T14:30:00", "2026-12-05T17:00:00-03:00"));

        assertThat(await(() -> status(id), "CANCELLED"::equals)).isEqualTo("CANCELLED");
    }

    @Test
    void mensagemRepetidaNaoEProcessadaDeNovo() throws Exception {
        long id = newAppointmentId();
        UUID eventId = UUID.randomUUID();
        String scheduled = eventJson(eventId, "SCHEDULED", id, "2026-12-20T14:30:00", "2026-12-05T16:00:00-03:00");
        publish("appointment.scheduled", scheduled);
        await(() -> status(id), "PENDING"::equals);

        // Simula o lembrete já enviado. Se a cópia da mensagem fosse processada de novo,
        // o lembrete voltaria para PENDING.
        jdbc.update("UPDATE appointment_reminders SET status = 'SENT', sent_at = ? WHERE appointment_id = ?",
                LocalDateTime.of(2026, 12, 19, 14, 30), id);
        publish("appointment.scheduled", scheduled);
        // Uma mensagem posterior, de outra consulta, serve de marcador: quando ela foi
        // processada, a cópia (enviada antes) também já foi.
        long marker = newAppointmentId();
        publish("appointment.scheduled",
                eventJson(UUID.randomUUID(), "SCHEDULED", marker, "2026-12-21T09:00:00", "2026-12-05T16:00:00-03:00"));
        await(() -> status(marker), "PENDING"::equals);

        assertThat(status(id)).isEqualTo("SENT");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM processed_events WHERE event_id = ?",
                Integer.class, eventId)).isEqualTo(1);
    }

    @Test
    void mensagemQueNaoDaParaProcessarVaiParaADlqDepoisDasTentativas() throws Exception {
        publish("appointment.scheduled", "isto não é JSON");
        publish("appointment.scheduled", """
                {"eventId":"%s","type":"SCHEDULED","scheduledAt":"2026-12-20T14:30:00",
                 "occurredAt":"2026-12-05T16:00:00-03:00"}
                """.formatted(UUID.randomUUID()));

        List<String> deadLetters = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            Message message = rabbitTemplate.receive(DLQ, 15_000);
            assertThat(message).as("mensagem %d na DLQ", i + 1).isNotNull();
            deadLetters.add(new String(message.getBody(), StandardCharsets.UTF_8));
        }

        assertThat(deadLetters).anyMatch(body -> body.contains("isto não é JSON"));
        assertThat(deadLetters).anyMatch(body -> body.contains("\"type\":\"SCHEDULED\"") && !body.contains("appointmentId"));
    }
}
