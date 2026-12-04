package com.hospital.scheduling.core.application.registration;

import com.hospital.scheduling.core.application.exception.DuplicateResourceException;
import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.patient.Patient;
import com.hospital.scheduling.core.domain.user.UserAccount;
import com.hospital.scheduling.core.gateway.PasswordHasher;
import com.hospital.scheduling.core.gateway.PatientGateway;
import com.hospital.scheduling.core.gateway.TransactionRunner;
import com.hospital.scheduling.core.gateway.UserGateway;

/**
 * Cadastra um paciente junto com a conta de acesso dele, para que ele possa entrar e ver as
 * próprias consultas. Só médicos e enfermeiros cadastram (é a recepção do hospital).
 * <p>
 * Paciente e conta são gravados na mesma transação: se o login já existir, o paciente
 * também não fica gravado.
 */
public class RegisterPatientUseCase {

    private final PatientGateway patientGateway;
    private final UserGateway userGateway;
    private final PasswordHasher passwordHasher;
    private final TransactionRunner transactionRunner;

    public RegisterPatientUseCase(PatientGateway patientGateway, UserGateway userGateway,
                                  PasswordHasher passwordHasher, TransactionRunner transactionRunner) {
        this.patientGateway = patientGateway;
        this.userGateway = userGateway;
        this.passwordHasher = passwordHasher;
        this.transactionRunner = transactionRunner;
    }

    public Patient execute(CurrentUser user, Command command) {
        if (!user.isStaff()) {
            throw new ForbiddenOperationException("Só médicos e enfermeiros podem cadastrar pacientes.");
        }
        // Valida os dois antes de gravar qualquer coisa, e antes do hash, que é caro.
        Patient patient = Patient.create(command.name(), command.email(), command.phone());
        AccountPassword.validate(command.password());
        String username = UserAccount.normalizeUsername(command.username());

        return transactionRunner.inTransaction(() -> {
            if (patientGateway.existsByEmail(patient.getEmail())) {
                throw new DuplicateResourceException("Já existe um paciente com o e-mail " + patient.getEmail() + ".");
            }
            if (username != null && userGateway.existsByUsername(username)) {
                throw new DuplicateResourceException("O login " + username + " já está em uso.");
            }
            Patient saved = patientGateway.save(patient);
            userGateway.save(UserAccount.forPatient(username, passwordHasher.hash(command.password()), saved.getId()));
            return saved;
        });
    }

    public record Command(String name, String email, String phone, String username, String password) {

        /** Não inclui a senha, para que ela não vá parar em logs. */
        @Override
        public String toString() {
            return "Command[name=" + name + ", email=" + email + ", username=" + username + "]";
        }
    }
}
