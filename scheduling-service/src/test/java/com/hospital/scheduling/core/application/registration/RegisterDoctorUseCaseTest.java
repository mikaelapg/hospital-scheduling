package com.hospital.scheduling.core.application.registration;

import com.hospital.scheduling.core.application.exception.DuplicateResourceException;
import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.doctor.Doctor;
import com.hospital.scheduling.core.domain.user.Role;
import com.hospital.scheduling.core.domain.user.UserAccount;
import com.hospital.scheduling.core.gateway.DoctorGateway;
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

import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegisterDoctorUseCaseTest {

    private static final CurrentUser DOCTOR = new CurrentUser(11L, "helena.becker", Role.DOCTOR, null, 1L);
    private static final CurrentUser PATIENT = new CurrentUser(10L, "mariana.klein", Role.PATIENT, 5L, null);

    private static final TransactionRunner DIRECT = new TransactionRunner() {
        @Override
        public <T> T inTransaction(Supplier<T> work) {
            return work.get();
        }
    };

    @Mock
    private DoctorGateway doctorGateway;

    @Mock
    private PatientGateway patientGateway;

    @Mock
    private UserGateway userGateway;

    @Mock
    private PasswordHasher passwordHasher;

    private RegisterDoctorUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new RegisterDoctorUseCase(doctorGateway, userGateway, passwordHasher, DIRECT);
    }

    private static RegisterDoctorUseCase.Command command() {
        return new RegisterDoctorUseCase.Command("Dr. Gustavo Kunz", "345678/rs", "Ortopedia",
                "gustavo.kunz", "senhaForte1");
    }

    @Test
    void cadastraOMedicoComContaDeAcesso() {
        when(doctorGateway.save(any())).thenAnswer(invocation -> {
            Doctor d = invocation.getArgument(0);
            return Doctor.restore(30L, d.getName(), d.getCrm(), d.getSpecialty());
        });
        when(passwordHasher.hash("senhaForte1")).thenReturn("$2a$10$hash");

        Doctor saved = useCase.execute(DOCTOR, command());

        assertThat(saved.getCrm()).isEqualTo("345678/RS");
        ArgumentCaptor<UserAccount> account = ArgumentCaptor.forClass(UserAccount.class);
        verify(userGateway).save(account.capture());
        assertThat(account.getValue().getRole()).isEqualTo(Role.DOCTOR);
        assertThat(account.getValue().getDoctorId()).isEqualTo(30L);
    }

    @Test
    void crmRepetidoEConflito() {
        when(doctorGateway.existsByCrm("345678/RS")).thenReturn(true);

        assertThatThrownBy(() -> useCase.execute(DOCTOR, command()))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("CRM");
        verify(doctorGateway, never()).save(any());
    }

    @Test
    void pacienteNaoCadastraMedico() {
        assertThatThrownBy(() -> useCase.execute(PATIENT, command()))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void listaDePacientesESoParaAEquipe() {
        ListPatientsUseCase listPatients = new ListPatientsUseCase(patientGateway);
        when(patientGateway.findAll()).thenReturn(List.of());

        assertThat(listPatients.execute(DOCTOR)).isEmpty();
        assertThatThrownBy(() -> listPatients.execute(PATIENT)).isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void listaDeMedicosEParaTodos() {
        when(doctorGateway.findAll()).thenReturn(List.of(Doctor.restore(1L, "Dra. Helena Becker", "123456/RS",
                "Cardiologia")));

        assertThat(new ListDoctorsUseCase(doctorGateway).execute(PATIENT)).hasSize(1);
    }
}
