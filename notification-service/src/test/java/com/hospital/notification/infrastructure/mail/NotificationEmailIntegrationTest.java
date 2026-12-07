package com.hospital.notification.infrastructure.mail;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospital.notification.support.IntegrationTestContainersConfig;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Do evento no RabbitMQ até o e-mail na caixa de entrada: os avisos são enviados a um Mailpit de
 * verdade (o mesmo do docker-compose.yml) e conferidos pela API dele. O agendador roda a cada
 * 300 ms aqui, para o teste não esperar.
 */
@SpringBootTest(properties = "app.notifications.interval-ms=300")
@Import(IntegrationTestContainersConfig.class)
@Testcontainers
class NotificationEmailIntegrationTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter BR =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", Locale.forLanguageTag("pt-BR"));

    @Container
    static final GenericContainer<?> MAILPIT = new GenericContainer<>("axllent/mailpit:v1.20.0")
            .withExposedPorts(1025, 8025)
            .waitingFor(Wait.forHttp("/api/v1/messages").forPort(8025));

    @DynamicPropertySource
    static void mailProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.host", MAILPIT::getHost);
        registry.add("spring.mail.port", () -> MAILPIT.getMappedPort(1025));
    }

    private final HttpClient http = HttpClient.newHttpClient();

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    private void publish(String type, long appointmentId, String email, LocalDateTime scheduledAt) {
        String json = """
                {"eventId":"%s","type":"%s","appointmentId":%d,"patientId":5,
                 "patientName":"Lucas Hoffmann","patientEmail":"%s",
                 "doctorId":2,"doctorName":"Dr. Rafael Schmitt","doctorSpecialty":"Clínica geral",
                 "scheduledAt":"%s","reason":"Dor lombar","occurredAt":"%s"}
                """.formatted(UUID.randomUUID(), type, appointmentId, email, scheduledAt,
                OffsetDateTime.now(ZONE));
        rabbitTemplate.send("hospital.appointments", "appointment." + type.toLowerCase(Locale.ROOT),
                MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .setContentEncoding("UTF-8")
                        .build());
    }

    /** Assuntos dos e-mails que o Mailpit recebeu para o endereço. */
    private List<String> subjectsTo(String email) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://" + MAILPIT.getHost() + ":"
                + MAILPIT.getMappedPort(8025) + "/api/v1/messages?limit=500")).GET().build();
        JsonNode body = objectMapper.readTree(http.send(request, HttpResponse.BodyHandlers.ofString()).body());
        List<String> subjects = new ArrayList<>();
        for (JsonNode message : body.path("messages")) {
            for (JsonNode to : message.path("To")) {
                if (email.equals(to.path("Address").asText())) {
                    subjects.add(message.path("Subject").asText());
                }
            }
        }
        return subjects;
    }

    private List<String> awaitSubjects(String email, int count) throws Exception {
        List<String> subjects = subjectsTo(email);
        for (int i = 0; i < 100 && subjects.size() < count; i++) {
            Thread.sleep(100);
            subjects = subjectsTo(email);
        }
        return subjects;
    }

    private static String newEmail() {
        return "lucas." + UUID.randomUUID() + "@email.com";
    }

    private static long newAppointmentId() {
        return ThreadLocalRandom.current().nextLong(1_000_000, 9_000_000);
    }

    @Test
    void consultaDaquiAPoucoRecebeConfirmacaoELembreteNaHora() throws Exception {
        String email = newEmail();
        long id = newAppointmentId();
        LocalDateTime scheduledAt = LocalDateTime.now(ZONE).truncatedTo(ChronoUnit.MINUTES).plusHours(3);

        publish("SCHEDULED", id, email, scheduledAt);

        assertThat(awaitSubjects(email, 2)).containsExactlyInAnyOrder(
                "Consulta agendada para " + BR.format(scheduledAt),
                "Lembrete: consulta em " + BR.format(scheduledAt));
        assertThat(jdbc.queryForObject("SELECT status FROM appointment_reminders WHERE appointment_id = ?",
                String.class, id)).isEqualTo("SENT");
    }

    @Test
    void consultaDistanteRecebeSoAConfirmacaoPorEnquanto() throws Exception {
        String email = newEmail();
        long id = newAppointmentId();
        LocalDateTime scheduledAt = LocalDateTime.now(ZONE).truncatedTo(ChronoUnit.MINUTES).plusDays(10);

        publish("SCHEDULED", id, email, scheduledAt);

        assertThat(awaitSubjects(email, 1)).containsExactly("Consulta agendada para " + BR.format(scheduledAt));
        Thread.sleep(1_000);
        assertThat(subjectsTo(email)).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT status FROM appointment_reminders WHERE appointment_id = ?",
                String.class, id)).isEqualTo("PENDING");
    }

    @Test
    void cancelamentoAvisaOPacienteENaoMandaLembrete() throws Exception {
        String email = newEmail();
        long id = newAppointmentId();
        LocalDateTime scheduledAt = LocalDateTime.now(ZONE).truncatedTo(ChronoUnit.MINUTES).plusDays(5);
        publish("SCHEDULED", id, email, scheduledAt);
        awaitSubjects(email, 1);

        publish("CANCELLED", id, email, scheduledAt);

        assertThat(awaitSubjects(email, 2)).containsExactlyInAnyOrder(
                "Consulta agendada para " + BR.format(scheduledAt),
                "Consulta de " + BR.format(scheduledAt) + " cancelada");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE appointment_id = ? AND status = 'SENT'",
                Integer.class, id)).isEqualTo(2);
    }
}
