package com.hospital.scheduling.infrastructure.security;

import com.hospital.scheduling.support.IntegrationTestContainersConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Autenticação HTTP Basic contra as contas de exemplo do banco (db/seed, senha "senha123"),
 * com a aplicação inteira de pé e o PostgreSQL no Testcontainers.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(IntegrationTestContainersConfig.class)
class SecurityIntegrationTest {

    private static final String PASSWORD = "senha123";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void semCredenciaisRetorna401PedindoBasic() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Basic realm=\"hospital-scheduling\""));
    }

    @Test
    void healthCheckNaoPedeLogin() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void outrosEndpointsDoActuatorNaoFicamExpostos() throws Exception {
        mockMvc.perform(get("/actuator/env").with(httpBasic("helena.becker", PASSWORD)))
                .andExpect(status().isNotFound());
    }

    @Test
    void senhaErradaRetorna401() throws Exception {
        mockMvc.perform(get("/api/me").with(httpBasic("helena.becker", "errada")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginInexistenteRetorna401() throws Exception {
        mockMvc.perform(get("/api/me").with(httpBasic("ninguem", PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void medicoAutenticadoVemLigadoAoCadastroDeMedico() throws Exception {
        mockMvc.perform(get("/api/me").with(httpBasic("helena.becker", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("helena.becker"))
                .andExpect(jsonPath("$.role").value("DOCTOR"))
                .andExpect(jsonPath("$.doctorId").value(notNullValue()))
                .andExpect(jsonPath("$.patientId").value(nullValue()));
    }

    @Test
    void pacienteAutenticadoVemLigadoAoCadastroDePaciente() throws Exception {
        mockMvc.perform(get("/api/me").with(httpBasic("mariana.klein", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PATIENT"))
                .andExpect(jsonPath("$.patientId").value(notNullValue()))
                .andExpect(jsonPath("$.doctorId").value(nullValue()));
    }

    @Test
    void enfermeiraNaoSeLigaANenhumCadastro() throws Exception {
        mockMvc.perform(get("/api/me").with(httpBasic("carla.muller", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("NURSE"))
                .andExpect(jsonPath("$.patientId").value(nullValue()))
                .andExpect(jsonPath("$.doctorId").value(nullValue()));
    }

    @ParameterizedTest
    @CsvSource({"Mariana.Klein", "MARIANA.KLEIN", "' mariana.klein '"})
    void loginNaoDiferenciaMaiusculas(String login) throws Exception {
        mockMvc.perform(get("/api/me").with(httpBasic(login, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("mariana.klein"));
    }
}
