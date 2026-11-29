package com.hospital.scheduling.core.domain.user;

import com.hospital.scheduling.core.domain.exception.DomainValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserAccountTest {

    private static final String HASH = "$2a$10$hash";

    @Test
    void contaDePacienteSeLigaAoPaciente() {
        UserAccount account = UserAccount.forPatient("  Mariana.Klein ", HASH, 5L);

        assertThat(account.getUsername()).isEqualTo("mariana.klein");
        assertThat(account.getRole()).isEqualTo(Role.PATIENT);
        assertThat(account.getPatientId()).isEqualTo(5L);
        assertThat(account.getDoctorId()).isNull();
    }

    @Test
    void contaDeMedicoSeLigaAoMedico() {
        UserAccount account = UserAccount.forDoctor("helena.becker", HASH, 2L);

        assertThat(account.getRole()).isEqualTo(Role.DOCTOR);
        assertThat(account.getDoctorId()).isEqualTo(2L);
        assertThat(account.getPatientId()).isNull();
    }

    @Test
    void contaDeEnfermeiroNaoSeLigaANinguem() {
        UserAccount account = UserAccount.forNurse("carla.muller", HASH);

        assertThat(account.getRole()).isEqualTo(Role.NURSE);
        assertThat(account.getPatientId()).isNull();
        assertThat(account.getDoctorId()).isNull();
    }

    @Test
    void recusaPerfilSemOCadastroCerto() {
        assertThatThrownBy(() -> UserAccount.forPatient("mariana", HASH, null))
                .isInstanceOf(DomainValidationException.class)
                .hasMessageContaining("paciente");
        assertThatThrownBy(() -> UserAccount.forDoctor("helena", HASH, null))
                .isInstanceOf(DomainValidationException.class)
                .hasMessageContaining("médico");
        assertThatThrownBy(() -> UserAccount.restore(1L, "carla", HASH, Role.NURSE, 5L, null))
                .isInstanceOf(DomainValidationException.class)
                .hasMessageContaining("enfermeiro");
        assertThatThrownBy(() -> UserAccount.restore(1L, "mariana", HASH, Role.PATIENT, 5L, 2L))
                .isInstanceOf(DomainValidationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ab", "joão", "maria klein", "maria@klein"})
    void recusaLoginInvalido(String username) {
        assertThatThrownBy(() -> UserAccount.forNurse(username, HASH))
                .isInstanceOf(DomainValidationException.class)
                .hasMessageContaining("login");
    }

    @Test
    void exigeHashEPerfil() {
        assertThatThrownBy(() -> UserAccount.forNurse("carla", " "))
                .isInstanceOf(DomainValidationException.class)
                .hasMessageContaining("senha");
        assertThatThrownBy(() -> UserAccount.restore(1L, "carla", HASH, null, null, null))
                .isInstanceOf(DomainValidationException.class)
                .hasMessageContaining("perfil");
    }

    @Test
    void toStringNaoExpoeOHash() {
        assertThat(UserAccount.forNurse("carla", HASH).toString()).doesNotContain(HASH);
    }
}
