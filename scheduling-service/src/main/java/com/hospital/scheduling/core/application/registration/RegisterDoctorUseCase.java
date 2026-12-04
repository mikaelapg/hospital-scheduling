package com.hospital.scheduling.core.application.registration;

import com.hospital.scheduling.core.application.exception.DuplicateResourceException;
import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.doctor.Doctor;
import com.hospital.scheduling.core.domain.user.UserAccount;
import com.hospital.scheduling.core.gateway.DoctorGateway;
import com.hospital.scheduling.core.gateway.PasswordHasher;
import com.hospital.scheduling.core.gateway.TransactionRunner;
import com.hospital.scheduling.core.gateway.UserGateway;

/**
 * Cadastra um médico junto com a conta de acesso dele. Só médicos e enfermeiros cadastram.
 * Médico e conta são gravados na mesma transação.
 */
public class RegisterDoctorUseCase {

    private final DoctorGateway doctorGateway;
    private final UserGateway userGateway;
    private final PasswordHasher passwordHasher;
    private final TransactionRunner transactionRunner;

    public RegisterDoctorUseCase(DoctorGateway doctorGateway, UserGateway userGateway,
                                 PasswordHasher passwordHasher, TransactionRunner transactionRunner) {
        this.doctorGateway = doctorGateway;
        this.userGateway = userGateway;
        this.passwordHasher = passwordHasher;
        this.transactionRunner = transactionRunner;
    }

    public Doctor execute(CurrentUser user, Command command) {
        if (!user.isStaff()) {
            throw new ForbiddenOperationException("Só médicos e enfermeiros podem cadastrar médicos.");
        }
        Doctor doctor = Doctor.create(command.name(), command.crm(), command.specialty());
        AccountPassword.validate(command.password());
        String username = UserAccount.normalizeUsername(command.username());

        return transactionRunner.inTransaction(() -> {
            if (doctorGateway.existsByCrm(doctor.getCrm())) {
                throw new DuplicateResourceException("Já existe um médico com o CRM " + doctor.getCrm() + ".");
            }
            if (username != null && userGateway.existsByUsername(username)) {
                throw new DuplicateResourceException("O login " + username + " já está em uso.");
            }
            Doctor saved = doctorGateway.save(doctor);
            userGateway.save(UserAccount.forDoctor(username, passwordHasher.hash(command.password()), saved.getId()));
            return saved;
        });
    }

    public record Command(String name, String crm, String specialty, String username, String password) {

        /** Não inclui a senha, para que ela não vá parar em logs. */
        @Override
        public String toString() {
            return "Command[name=" + name + ", crm=" + crm + ", username=" + username + "]";
        }
    }
}
