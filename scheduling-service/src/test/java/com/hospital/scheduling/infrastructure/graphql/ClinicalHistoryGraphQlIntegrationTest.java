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

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Concluir a consulta e editar as anotações pelo /graphql. Cada teste cria o próprio paciente
 * com uma consulta agendada que já passou do horário, pronta para ser concluída.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureHttpGraphQlTester
@Import(IntegrationTestContainersConfig.class)
class ClinicalHistoryGraphQlIntegrationTest {

    private static final String PASSWORD = "senha123";
    /** Cada teste usa um horário diferente: a médica não pode ter duas consultas agendadas no mesmo. */
    private static final AtomicInteger HOURS_AGO = new AtomicInteger(48);

    private static final String COMPLETE = """
            mutation($id: ID!, $notes: String!) {
              completeAppointment(id: $id, clinicalNotes: $notes) { id status clinicalNotes }
            }
            """;

    private static final String UPDATE_NOTES = """
            mutation($id: ID!, $notes: String!) {
              updateClinicalNotes(id: $id, clinicalNotes: $notes) { id status clinicalNotes }
            }
            """;

    @Autowired
    private HttpGraphQlTester graphQlTester;

    @Autowired
    private JdbcTemplate jdbc;

    private Long appointmentId;

    @BeforeEach
    void setUp() {
        Long patientId = jdbc.queryForObject("""
                INSERT INTO patients (name, email, phone, created_at, updated_at)
                VALUES ('Pedro Wagner', ?, '(51) 99222-3344', now(), now()) RETURNING id
                """, Long.class, "pedro." + UUID.randomUUID() + "@email.com");
        Long doctorId = jdbc.queryForObject("SELECT id FROM doctors WHERE crm = '123456/RS'", Long.class);
        appointmentId = jdbc.queryForObject("""
                INSERT INTO appointments (patient_id, doctor_id, scheduled_at, reason, status, created_at, updated_at)
                VALUES (?, ?, date_trunc('hour', now()) - make_interval(hours => ?), 'Febre', 'SCHEDULED', now(), now())
                RETURNING id
                """, Long.class, patientId, doctorId, HOURS_AGO.incrementAndGet());
    }

    private HttpGraphQlTester as(String username) {
        return graphQlTester.mutate().headers(headers -> headers.setBasicAuth(username, PASSWORD)).build();
    }

    @Test
    void medicoConcluiEDepoisEditaAsAnotacoes() {
        as("rafael.schmitt").document(COMPLETE)
                .variable("id", appointmentId).variable("notes", "Virose. Repouso e hidratação.").execute()
                .path("completeAppointment.status").entity(String.class).isEqualTo("COMPLETED")
                .path("completeAppointment.clinicalNotes").entity(String.class)
                .isEqualTo("Virose. Repouso e hidratação.");

        as("helena.becker").document(UPDATE_NOTES)
                .variable("id", appointmentId).variable("notes", "Virose. Repouso, hidratação e retorno se a febre voltar.")
                .execute()
                .path("updateClinicalNotes.clinicalNotes").entity(String.class)
                .isEqualTo("Virose. Repouso, hidratação e retorno se a febre voltar.");
    }

    @Test
    void enfermeiraNaoConcluiNemEditaAnotacoes() {
        as("carla.muller").document(COMPLETE)
                .variable("id", appointmentId).variable("notes", "Anotações").execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.FORBIDDEN)
                .verify();

        as("carla.muller").document(UPDATE_NOTES)
                .variable("id", appointmentId).variable("notes", "Anotações").execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.FORBIDDEN)
                .verify();
    }

    @Test
    void pacienteNaoEditaOProprioHistorico() {
        as("mariana.klein").document(UPDATE_NOTES)
                .variable("id", appointmentId).variable("notes", "Anotações").execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.FORBIDDEN)
                .verify();
    }

    @Test
    void naoEditaAnotacoesAntesDeConcluir() {
        as("helena.becker").document(UPDATE_NOTES)
                .variable("id", appointmentId).variable("notes", "Anotações").execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.BAD_REQUEST)
                .verify();
    }

    @Test
    void anotacoesEmBrancoSaoRecusadas() {
        as("helena.becker").document(COMPLETE)
                .variable("id", appointmentId).variable("notes", "   ").execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.BAD_REQUEST)
                .verify();
    }
}
