package com.hospital.scheduling.infrastructure.graphql;

import com.hospital.scheduling.support.IntegrationTestContainersConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Mutations de agenda pelo endpoint /graphql, com as contas de exemplo do db/seed.
 * <p>
 * Cada teste cria o próprio paciente e usa um horário só dele, bem no futuro, para não mexer
 * nas consultas de exemplo que os testes de histórico conferem.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureHttpGraphQlTester
@Import(IntegrationTestContainersConfig.class)
class AppointmentMutationGraphQlIntegrationTest {

    private static final String PASSWORD = "senha123";
    private static final AtomicInteger SLOT = new AtomicInteger();

    private static final String SCHEDULE = """
            mutation($input: ScheduleAppointmentInput!) {
              scheduleAppointment(input: $input) {
                id status scheduledAt reason
                patient { name }
                doctor { crm }
              }
            }
            """;

    private static final String RESCHEDULE = """
            mutation($id: ID!, $input: RescheduleAppointmentInput!) {
              rescheduleAppointment(id: $id, input: $input) { id status scheduledAt reason doctor { crm } }
            }
            """;

    private static final String CANCEL = "mutation($id: ID!) { cancelAppointment(id: $id) { id status } }";

    @Autowired
    private HttpGraphQlTester graphQlTester;

    @Autowired
    private JdbcTemplate jdbc;

    private Long patientId;
    private Long helenaId;
    private Long rafaelId;

    @BeforeEach
    void setUp() {
        patientId = jdbc.queryForObject("""
                INSERT INTO patients (name, email, phone, created_at, updated_at)
                VALUES ('Joana Fischer', ?, '(51) 99111-2233', now(), now()) RETURNING id
                """, Long.class, "joana." + UUID.randomUUID() + "@email.com");
        helenaId = jdbc.queryForObject("SELECT id FROM doctors WHERE crm = '123456/RS'", Long.class);
        rafaelId = jdbc.queryForObject("SELECT id FROM doctors WHERE crm = '234567/RS'", Long.class);
    }

    private HttpGraphQlTester as(String username) {
        return graphQlTester.mutate().headers(headers -> headers.setBasicAuth(username, PASSWORD)).build();
    }

    /** Um horário livre, só deste teste: daqui a 90 dias, uma hora diferente a cada chamada. */
    private static String freeSlot() {
        return LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).truncatedTo(ChronoUnit.HOURS)
                .plusDays(90).plusHours(SLOT.incrementAndGet()).toString();
    }

    private Map<String, Object> input(Long doctorId, String scheduledAt) {
        return Map.of("patientId", patientId, "doctorId", doctorId, "scheduledAt", scheduledAt,
                "reason", "Consulta de rotina");
    }

    private String schedule(Long doctorId, String scheduledAt) {
        return as("carla.muller").document(SCHEDULE).variable("input", input(doctorId, scheduledAt)).execute()
                .path("scheduleAppointment.id").entity(String.class).get();
    }

    @Test
    void enfermeiraAgendaConsulta() {
        String slot = freeSlot();

        as("carla.muller").document(SCHEDULE).variable("input", input(helenaId, slot)).execute()
                .path("scheduleAppointment.status").entity(String.class).isEqualTo("SCHEDULED")
                .path("scheduleAppointment.scheduledAt").entity(String.class).isEqualTo(slot)
                .path("scheduleAppointment.patient.name").entity(String.class).isEqualTo("Joana Fischer")
                .path("scheduleAppointment.doctor.crm").entity(String.class).isEqualTo("123456/RS");
    }

    @Test
    void medicoAgendaConsulta() {
        as("rafael.schmitt").document(SCHEDULE).variable("input", input(rafaelId, freeSlot())).execute()
                .path("scheduleAppointment.status").entity(String.class).isEqualTo("SCHEDULED");
    }

    @Test
    void pacienteNaoAgenda() {
        as("mariana.klein").document(SCHEDULE).variable("input", input(helenaId, freeSlot())).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.FORBIDDEN)
                .verify();
    }

    @Test
    void horarioOcupadoDoMedicoEConflito() {
        String slot = freeSlot();
        schedule(helenaId, slot);

        as("carla.muller").document(SCHEDULE).variable("input", input(helenaId, slot)).execute()
                .errors()
                .expect(error -> "CONFLICT".equals(error.getExtensions().get("classification")))
                .verify();
    }

    @Test
    void outroMedicoNoMesmoHorarioNaoEConflito() {
        String slot = freeSlot();
        schedule(helenaId, slot);

        as("carla.muller").document(SCHEDULE).variable("input", input(rafaelId, slot)).execute()
                .path("scheduleAppointment.status").entity(String.class).isEqualTo("SCHEDULED");
    }

    @Test
    void dataNoPassadoOuMalFormatadaEBadRequest() {
        as("carla.muller").document(SCHEDULE).variable("input", input(helenaId, "2020-01-10T10:00")).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.BAD_REQUEST)
                .verify();

        as("carla.muller").document(SCHEDULE).variable("input", input(helenaId, "10/12/2026 14h")).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.BAD_REQUEST
                        && error.getMessage().contains("2026-12-10T14:30"))
                .verify();
    }

    @Test
    void medicoInexistenteNaoEEncontrado() {
        as("carla.muller").document(SCHEDULE).variable("input", input(999999L, freeSlot())).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.NOT_FOUND)
                .verify();
    }

    @Test
    void remarcaParaOutroMedicoEHorarioMantendoOMotivo() {
        String id = schedule(helenaId, freeSlot());
        String newSlot = freeSlot();

        as("helena.becker").document(RESCHEDULE).variable("id", id)
                .variable("input", Map.of("doctorId", rafaelId, "scheduledAt", newSlot)).execute()
                .path("rescheduleAppointment.scheduledAt").entity(String.class).isEqualTo(newSlot)
                .path("rescheduleAppointment.doctor.crm").entity(String.class).isEqualTo("234567/RS")
                .path("rescheduleAppointment.reason").entity(String.class).isEqualTo("Consulta de rotina");
    }

    @Test
    void cancelaEDepoisNaoDeixaCancelarDeNovo() {
        String id = schedule(helenaId, freeSlot());

        as("carla.muller").document(CANCEL).variable("id", id).execute()
                .path("cancelAppointment.status").entity(String.class).isEqualTo("CANCELLED");

        as("carla.muller").document(CANCEL).variable("id", id).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.BAD_REQUEST)
                .verify();
    }

    @Test
    void cancelarLiberaOHorarioDoMedico() {
        String slot = freeSlot();
        String id = schedule(helenaId, slot);
        as("carla.muller").document(CANCEL).variable("id", id).execute();

        as("carla.muller").document(SCHEDULE).variable("input", input(helenaId, slot)).execute()
                .path("scheduleAppointment.status").entity(String.class).isEqualTo("SCHEDULED");
    }

    @Test
    void pacienteNaoCancela() {
        String id = schedule(helenaId, freeSlot());

        as("mariana.klein").document(CANCEL).variable("id", id).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.FORBIDDEN)
                .verify();
    }
}
