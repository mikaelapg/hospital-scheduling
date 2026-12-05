package com.hospital.scheduling.infrastructure.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospital.scheduling.support.IntegrationTestContainersConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Do GraphQL até o RabbitMQ: agendar e cancelar uma consulta precisam gravar o evento no outbox
 * e o publicador precisa entregá-lo no exchange {@code hospital.appointments}.
 * <p>
 * O teste cria a própria fila, ligada ao exchange com {@code appointment.#}, como o serviço de
 * notificações fará.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureHttpGraphQlTester
@Import(IntegrationTestContainersConfig.class)
class OutboxRelayIntegrationTest {

    private static final long RECEIVE_TIMEOUT_MS = 10_000;

    @Autowired
    private HttpGraphQlTester graphQlTester;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AmqpAdmin amqpAdmin;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private TopicExchange appointmentsExchange;

    @Autowired
    private ObjectMapper objectMapper;

    private String queue;
    private Long patientId;
    private Long doctorId;

    @BeforeEach
    void setUp() {
        // Fila comum (não exclusiva), com nome único: uma fila exclusiva some quando a conexão
        // que a declarou é trocada, o que pode acontecer no meio do teste.
        Queue testQueue = new Queue("test.appointments." + UUID.randomUUID(), false, false, false);
        amqpAdmin.declareQueue(testQueue);
        amqpAdmin.declareBinding(BindingBuilder.bind(testQueue).to(appointmentsExchange).with("appointment.#"));
        queue = testQueue.getName();

        patientId = jdbc.queryForObject("""
                INSERT INTO patients (name, email, phone, created_at, updated_at)
                VALUES ('Ana Schneider', ?, '(51) 99444-5566', now(), now()) RETURNING id
                """, Long.class, "ana." + UUID.randomUUID() + "@email.com");
        doctorId = jdbc.queryForObject("SELECT id FROM doctors WHERE crm = '234567/RS'", Long.class);
    }

    @AfterEach
    void tearDown() {
        amqpAdmin.deleteQueue(queue);
    }

    private HttpGraphQlTester asNurse() {
        return graphQlTester.mutate().headers(headers -> headers.setBasicAuth("carla.muller", "senha123")).build();
    }

    /** Recebe mensagens da fila do teste até achar a da consulta pedida, com o tipo pedido. */
    private Message receiveFor(String appointmentId, String type) throws Exception {
        for (int i = 0; i < 20; i++) {
            Message message = rabbitTemplate.receive(queue, RECEIVE_TIMEOUT_MS);
            assertThat(message).as("mensagem %s da consulta %s", type, appointmentId).isNotNull();
            JsonNode body = objectMapper.readTree(new String(message.getBody(), StandardCharsets.UTF_8));
            if (body.get("appointmentId").asText().equals(appointmentId) && body.get("type").asText().equals(type)) {
                return message;
            }
        }
        throw new AssertionError("Mensagem " + type + " da consulta " + appointmentId + " não chegou.");
    }

    @Test
    void agendarPublicaOEventoComOsDadosDoPacienteParaANotificacao() throws Exception {
        String slot = LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).truncatedTo(ChronoUnit.HOURS)
                .plusDays(120).toString();

        String id = asNurse().document("""
                        mutation($input: ScheduleAppointmentInput!) { scheduleAppointment(input: $input) { id } }
                        """)
                .variable("input", Map.of("patientId", patientId, "doctorId", doctorId, "scheduledAt", slot,
                        "reason", "Dor de garganta"))
                .execute().path("scheduleAppointment.id").entity(String.class).get();

        Message message = receiveFor(id, "SCHEDULED");
        JsonNode body = objectMapper.readTree(new String(message.getBody(), StandardCharsets.UTF_8));

        assertThat(message.getMessageProperties().getReceivedRoutingKey()).isEqualTo("appointment.scheduled");
        assertThat(message.getMessageProperties().getMessageId()).isEqualTo(body.get("eventId").asText());
        assertThat(body.get("patientName").asText()).isEqualTo("Ana Schneider");
        assertThat(body.get("patientEmail").asText()).startsWith("ana.");
        assertThat(body.get("doctorName").asText()).isEqualTo("Dr. Rafael Schmitt");
        assertThat(body.get("scheduledAt").asText()).startsWith(slot);
        assertThat(body.get("reason").asText()).isEqualTo("Dor de garganta");
        assertThat(body.has("clinicalNotes")).isFalse();
    }

    @Test
    void cancelarPublicaOEventoEOOutboxFicaMarcadoComoPublicado() throws Exception {
        String slot = LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).truncatedTo(ChronoUnit.HOURS)
                .plusDays(121).toString();
        String id = asNurse().document("""
                        mutation($input: ScheduleAppointmentInput!) { scheduleAppointment(input: $input) { id } }
                        """)
                .variable("input", Map.of("patientId", patientId, "doctorId", doctorId, "scheduledAt", slot))
                .execute().path("scheduleAppointment.id").entity(String.class).get();

        asNurse().document("mutation($id: ID!) { cancelAppointment(id: $id) { status } }")
                .variable("id", id).execute()
                .path("cancelAppointment.status").entity(String.class).isEqualTo("CANCELLED");

        Message cancelled = receiveFor(id, "CANCELLED");
        assertThat(cancelled.getMessageProperties().getReceivedRoutingKey()).isEqualTo("appointment.cancelled");

        // O published_at é gravado quando a transação do publicador termina, logo depois do envio.
        Integer pending = null;
        for (int i = 0; i < 50; i++) {
            pending = jdbc.queryForObject(
                    "SELECT count(*) FROM outbox_events WHERE appointment_id = ? AND published_at IS NULL",
                    Integer.class, Long.valueOf(id));
            if (pending == 0) {
                break;
            }
            Thread.sleep(100);
        }
        assertThat(pending).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE appointment_id = ?",
                Integer.class, Long.valueOf(id))).isEqualTo(2);
    }
}
