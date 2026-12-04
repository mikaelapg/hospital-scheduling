package com.hospital.scheduling.core.application.registration;

import com.hospital.scheduling.core.application.exception.DuplicateResourceException;
import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.exception.DomainValidationException;
import com.hospital.scheduling.core.domain.patient.Patient;
import com.hospital.scheduling.core.domain.user.Role;
import com.hospital.scheduling.core.domain.user.UserAccount;
import com.hospital.scheduling.core.gateway.PasswordHasher;
import com.hospital.scheduling.core.gateway.PatientGateway;
import com.hospital.scheduling.core.gateway.TransactionRunner;
import com.hospital.scheduling.core.gateway.UserGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegisterPatientUseCaseTest {

    private static final CurrentUser NURSE = new CurrentUser(12L, "carla.muller", Role.NURSE, null, null);
    private static final CurrentUser PATIENT = new CurrentUser(10L, "mariana.klein", Role.PATIENT, 5L, null);

    /** Roda o trabalho direto, sem transação: nos testes unitários só importa a ordem das chamadas. */
    private static final TransactionRunner DIRECT = new TransactionRunner() {
        @Override
        public <T> T inTransaction(Supplier<T> work) {
            return work.get();
        }
    };

    @Mock
    private PatientGateway patientGateway;

    @Mock
    private UserGateway userGateway;

    @Mock
    private PasswordHasher passwordHasher;

    private RegisterPatientUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new RegisterPatientUseCase(patientGateway, userGateway, passwordHasher, DIRECT);
    }

    private static RegisterPatientUseCase.Command command(String password) {
        return new RegisterPatientUseCase.Command("Bruna Lenz", "bruna.lenz@email.com", "(51) 99333-4455",
                "Bruna.Lenz", password);
    }

    @Test
    void cadastraOPacienteComContaDeAcessoESenhaEmHash() {
        when(patientGateway.save(any())).thenAnswer(invocation -> {
            Patient p = invocation.getArgument(0);
            return Patient.restore(20L, p.getName(), p.getEmail(), p.getPhone());
        });
        when(passwordHasher.hash("senhaForte1")).thenReturn("$2a$10$hash");

        Patient saved = useCase.execute(NURSE, command("senhaForte1"));

        assertThat(saved.getId()).isEqualTo(20L);
        ArgumentCaptor<UserAccount> account = ArgumentCaptor.forClass(UserAccount.class);
        verify(userGateway).save(account.capture());
        assertThat(account.getValue().getUsername()).isEqualTo("bruna.lenz");
        assertThat(account.getValue().getPasswordHash()).isEqualTo("$2a$10$hash");
        assertThat(account.getValue().getRole()).isEqualTo(Role.PATIENT);
        assertThat(account.getValue().getPatientId()).isEqualTo(20L);
    }

    @Test
    void pacienteNaoCadastraOutrosPacientes() {
        assertThatThrownBy(() -> useCase.execute(PATIENT, command("senhaForte1")))
                .isInstanceOf(ForbiddenOperationException.class);
        verifyNoInteractions(patientGateway, userGateway, passwordHasher);
    }

    @Test
    void senhaCurtaERecusadaAntesDeGravar() {
        assertThatThrownBy(() -> useCase.execute(NURSE, command("1234")))
                .isInstanceOf(DomainValidationException.class)
                .hasMessageContaining("8");
        verifyNoInteractions(patientGateway, userGateway, passwordHasher);
    }

    @Test
    void emailRepetidoEConflito() {
        when(patientGateway.existsByEmail("bruna.lenz@email.com")).thenReturn(true);

        assertThatThrownBy(() -> useCase.execute(NURSE, command("senhaForte1")))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("e-mail");
        verify(patientGateway, never()).save(any());
    }

    @Test
    void loginRepetidoEConflitoENaoGravaOPaciente() {
        when(userGateway.existsByUsername("bruna.lenz")).thenReturn(true);

        assertThatThrownBy(() -> useCase.execute(NURSE, command("senhaForte1")))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("login");
        verify(patientGateway, never()).save(any());
    }

    @Test
    void comandoNaoMostraASenhaNoToString() {
        assertThat(command("senhaForte1").toString()).doesNotContain("senhaForte1");
    }
}
