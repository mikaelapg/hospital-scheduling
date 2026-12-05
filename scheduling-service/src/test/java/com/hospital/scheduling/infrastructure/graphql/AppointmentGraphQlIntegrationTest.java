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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Queries de histórico pelo endpoint /graphql, com autenticação básica e as contas e
 * consultas de exemplo do db/seed (senha "senha123"):
 * Mariana tem 4 consultas (1 realizada, 1 cancelada, 2 agendadas no futuro) e Lucas tem 1.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureHttpGraphQlTester
@Import(IntegrationTestContainersConfig.class)
class AppointmentGraphQlIntegrationTest {

    private static final String PASSWORD = "senha123";

    private static final String HISTORY = """
            query($patientId: ID, $filter: AppointmentFilter) {
              patientAppointments(patientId: $patientId, filter: $filter) {
                id status scheduledAt reason clinicalNotes
                patient { id name }
                doctor { name crm specialty }
              }
            }
            """;

    @Autowired
    private HttpGraphQlTester graphQlTester;

    @Autowired
    private JdbcTemplate jdbc;

    private Long marianaId;
    private Long lucasId;

    @BeforeEach
    void setUp() {
        marianaId = jdbc.queryForObject("SELECT id FROM patients WHERE email = 'mariana.klein@email.com'", Long.class);
        lucasId = jdbc.queryForObject("SELECT id FROM patients WHERE email = 'lucas.hoffmann@email.com'", Long.class);
    }

    private HttpGraphQlTester as(String username) {
        return graphQlTester.mutate().headers(headers -> headers.setBasicAuth(username, PASSWORD)).build();
    }

    @Test
    void pacienteVeAsPropriasConsultasSemInformarId() {
        List<String> names = as("mariana.klein").document(HISTORY).execute()
                .path("patientAppointments[*].patient.name").entityList(String.class).get();

        assertThat(names).hasSize(4).containsOnly("Mariana Klein");
    }

    @Test
    void historicoTrazMedicoComCrmEAnotacoesDaConsultaRealizada() {
        as("mariana.klein").document(HISTORY).execute()
                .path("patientAppointments[0].status").entity(String.class).isEqualTo("COMPLETED")
                .path("patientAppointments[0].doctor.crm").entity(String.class).isEqualTo("123456/RS")
                .path("patientAppointments[0].clinicalNotes").entity(String.class)
                .satisfies(notes -> assertThat(notes).contains("Eletrocardiograma"));
    }

    @Test
    void pacienteFiltraSoAsFuturas() {
        List<String> statuses = as("mariana.klein").document(HISTORY).variable("filter", "UPCOMING").execute()
                .path("patientAppointments[*].status").entityList(String.class).get();

        assertThat(statuses).hasSize(2).containsOnly("SCHEDULED");
    }

    @Test
    void pacienteFiltraSoAsPassadas() {
        List<String> statuses = as("mariana.klein").document(HISTORY).variable("filter", "PAST").execute()
                .path("patientAppointments[*].status").entityList(String.class).get();

        assertThat(statuses).containsExactly("COMPLETED", "CANCELLED");
    }

    @Test
    void pacienteNaoVeOHistoricoDeOutroPaciente() {
        as("mariana.klein").document(HISTORY).variable("patientId", lucasId).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.FORBIDDEN)
                .verify();
    }

    @Test
    void medicoVeOHistoricoDeQualquerPaciente() {
        as("helena.becker").document(HISTORY).variable("patientId", lucasId).execute()
                .path("patientAppointments[*].patient.name").entityList(String.class)
                .containsExactly("Lucas Hoffmann");
    }

    @Test
    void enfermeiraVeOHistoricoDeQualquerPaciente() {
        as("carla.muller").document(HISTORY)
                .variable("patientId", marianaId).variable("filter", "UPCOMING").execute()
                .path("patientAppointments").entityList(Object.class).hasSize(2);
    }

    @Test
    void equipeSemInformarPacienteRecebeBadRequest() {
        as("carla.muller").document(HISTORY).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.BAD_REQUEST)
                .verify();
    }

    @Test
    void pacienteInexistenteRecebeNotFound() {
        as("helena.becker").document(HISTORY).variable("patientId", 999999).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.NOT_FOUND)
                .verify();
    }

    @Test
    void pacienteVeUmaConsultaPropriaPeloIdMasNaoADeOutro() {
        Long own = jdbc.queryForObject("SELECT id FROM appointments WHERE patient_id = ? LIMIT 1", Long.class, marianaId);
        Long other = jdbc.queryForObject("SELECT id FROM appointments WHERE patient_id = ? LIMIT 1", Long.class, lucasId);
        String document = "query($id: ID!) { appointment(id: $id) { id patient { name } } }";

        as("mariana.klein").document(document).variable("id", own).execute()
                .path("appointment.patient.name").entity(String.class).isEqualTo("Mariana Klein");

        as("mariana.klein").document(document).variable("id", other).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.FORBIDDEN)
                .verify();
    }
}
