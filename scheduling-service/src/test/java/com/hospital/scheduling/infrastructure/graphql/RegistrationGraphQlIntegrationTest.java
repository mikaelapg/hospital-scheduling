package com.hospital.scheduling.infrastructure.graphql;

import com.hospital.scheduling.support.IntegrationTestContainersConfig;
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
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** Cadastro e listagem de pacientes e médicos pelo /graphql. */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureHttpGraphQlTester
@Import(IntegrationTestContainersConfig.class)
class RegistrationGraphQlIntegrationTest {

    private static final String PASSWORD = "senha123";
    private static final AtomicInteger SEQ = new AtomicInteger();

    private static final String CREATE_PATIENT = """
            mutation($input: CreatePatientInput!) { createPatient(input: $input) { id name email phone } }
            """;

    private static final String CREATE_DOCTOR = """
            mutation($input: CreateDoctorInput!) { createDoctor(input: $input) { id name crm specialty } }
            """;

    @Autowired
    private HttpGraphQlTester graphQlTester;

    @Autowired
    private JdbcTemplate jdbc;

    private HttpGraphQlTester as(String username, String password) {
        return graphQlTester.mutate().headers(headers -> headers.setBasicAuth(username, password)).build();
    }

    private HttpGraphQlTester as(String username) {
        return as(username, PASSWORD);
    }

    private static Map<String, Object> patientInput(String username, String email) {
        return Map.of("name", "Bruna Lenz", "email", email, "phone", "(51) 99333-4455",
                "username", username, "password", "senhaForte1");
    }

    @Test
    void enfermeiraCadastraPacienteQueJaConsegueEntrar() {
        int n = SEQ.incrementAndGet();
        String username = "bruna.lenz" + n;

        as("carla.muller").document(CREATE_PATIENT)
                .variable("input", patientInput(username, "bruna" + n + "@email.com")).execute()
                .path("createPatient.name").entity(String.class).isEqualTo("Bruna Lenz")
                .path("createPatient.email").entity(String.class).isEqualTo("bruna" + n + "@email.com");

        // A paciente nova entra com a própria senha e vê o histórico dela, ainda vazio.
        as(username, "senhaForte1").document("{ patientAppointments { id } }").execute()
                .path("patientAppointments").entityList(Object.class).hasSize(0);
    }

    @Test
    void senhaFicaGuardadaComoHashBCrypt() {
        int n = SEQ.incrementAndGet();
        String username = "bruna.lenz" + n;
        as("carla.muller").document(CREATE_PATIENT)
                .variable("input", patientInput(username, "bruna" + n + "@email.com")).execute()
                .path("createPatient.id").hasValue();

        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE username = ?", String.class, username);

        assertThat(hash).startsWith("$2").doesNotContain("senhaForte1");
    }

    @Test
    void emailOuLoginRepetidoEConflitoENaoDeixaPacienteSemConta() {
        int n = SEQ.incrementAndGet();
        String email = "bruna" + n + "@email.com";
        as("carla.muller").document(CREATE_PATIENT).variable("input", patientInput("bruna.lenz" + n, email))
                .execute().path("createPatient.id").hasValue();

        as("carla.muller").document(CREATE_PATIENT).variable("input", patientInput("outro.login" + n, email))
                .execute().errors()
                .expect(error -> "CONFLICT".equals(error.getExtensions().get("classification")))
                .verify();

        String newEmail = "bruna.nova" + n + "@email.com";
        as("carla.muller").document(CREATE_PATIENT).variable("input", patientInput("bruna.lenz" + n, newEmail))
                .execute().errors()
                .expect(error -> "CONFLICT".equals(error.getExtensions().get("classification")))
                .verify();

        Integer orphans = jdbc.queryForObject("SELECT count(*) FROM patients WHERE email = ?", Integer.class, newEmail);
        assertThat(orphans).isZero();
    }

    @Test
    void senhaCurtaEBadRequest() {
        Map<String, Object> input = Map.of("name", "Bruna Lenz", "email", "curta@email.com",
                "username", "senha.curta", "password", "123");

        as("carla.muller").document(CREATE_PATIENT).variable("input", input).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.BAD_REQUEST)
                .verify();
    }

    @Test
    void pacienteNaoCadastraNemListaPacientes() {
        int n = SEQ.incrementAndGet();
        as("mariana.klein").document(CREATE_PATIENT)
                .variable("input", patientInput("bruna.lenz" + n, "bruna" + n + "@email.com")).execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.FORBIDDEN)
                .verify();

        as("mariana.klein").document("{ patients { id } }").execute()
                .errors()
                .expect(error -> error.getErrorType() == ErrorType.FORBIDDEN)
                .verify();
    }

    @Test
    void equipeListaPacientes() {
        List<String> names = as("helena.becker").document("{ patients { name } }").execute()
                .path("patients[*].name").entityList(String.class).get();

        assertThat(names).contains("Mariana Klein", "Lucas Hoffmann");
    }

    @Test
    void todosVeemOsMedicosEmOrdemDeNome() {
        List<String> names = as("mariana.klein").document("{ doctors { name crm } }").execute()
                .path("doctors[*].name").entityList(String.class).get();

        assertThat(names).contains("Dr. Rafael Schmitt", "Dra. Helena Becker").isSorted();
    }

    @Test
    void medicoCadastraMedicoECrmRepetidoEConflito() {
        int n = SEQ.incrementAndGet();
        String crm = (400000 + n) + "/rs";
        Map<String, Object> input = Map.of("name", "Dr. Gustavo Kunz", "crm", crm, "specialty", "Ortopedia",
                "username", "gustavo.kunz" + n, "password", "senhaForte1");

        as("helena.becker").document(CREATE_DOCTOR).variable("input", input).execute()
                .path("createDoctor.crm").entity(String.class).isEqualTo((400000 + n) + "/RS");

        Map<String, Object> sameCrm = Map.of("name", "Dr. Outro", "crm", crm, "specialty", "Pediatria",
                "username", "outro.medico" + n, "password", "senhaForte1");
        as("helena.becker").document(CREATE_DOCTOR).variable("input", sameCrm).execute()
                .errors()
                .expect(error -> "CONFLICT".equals(error.getExtensions().get("classification")))
                .verify();
    }
}
