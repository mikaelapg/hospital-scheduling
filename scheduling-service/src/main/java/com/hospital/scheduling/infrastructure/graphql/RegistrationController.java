package com.hospital.scheduling.infrastructure.graphql;

import com.hospital.scheduling.core.application.registration.ListDoctorsUseCase;
import com.hospital.scheduling.core.application.registration.ListPatientsUseCase;
import com.hospital.scheduling.core.application.registration.RegisterDoctorUseCase;
import com.hospital.scheduling.core.application.registration.RegisterPatientUseCase;
import com.hospital.scheduling.core.domain.doctor.Doctor;
import com.hospital.scheduling.core.domain.patient.Patient;
import com.hospital.scheduling.infrastructure.security.AuthenticatedUser;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;

import java.util.List;

/** Cadastro e listagem de pacientes e médicos. */
@Controller
public class RegistrationController {

    private final RegisterPatientUseCase registerPatient;
    private final RegisterDoctorUseCase registerDoctor;
    private final ListPatientsUseCase listPatients;
    private final ListDoctorsUseCase listDoctors;

    public RegistrationController(RegisterPatientUseCase registerPatient, RegisterDoctorUseCase registerDoctor,
                                  ListPatientsUseCase listPatients, ListDoctorsUseCase listDoctors) {
        this.registerPatient = registerPatient;
        this.registerDoctor = registerDoctor;
        this.listPatients = listPatients;
        this.listDoctors = listDoctors;
    }

    @QueryMapping
    @PreAuthorize("hasAnyRole('DOCTOR', 'NURSE')")
    public List<Patient> patients(@AuthenticationPrincipal AuthenticatedUser user) {
        return listPatients.execute(user.toCurrentUser());
    }

    @QueryMapping
    public List<Doctor> doctors(@AuthenticationPrincipal AuthenticatedUser user) {
        return listDoctors.execute(user.toCurrentUser());
    }

    @MutationMapping
    @PreAuthorize("hasAnyRole('DOCTOR', 'NURSE')")
    public Patient createPatient(@AuthenticationPrincipal AuthenticatedUser user,
                                 @Argument CreatePatientInput input) {
        return registerPatient.execute(user.toCurrentUser(), new RegisterPatientUseCase.Command(
                input.name(), input.email(), input.phone(), input.username(), input.password()));
    }

    @MutationMapping
    @PreAuthorize("hasAnyRole('DOCTOR', 'NURSE')")
    public Doctor createDoctor(@AuthenticationPrincipal AuthenticatedUser user,
                               @Argument CreateDoctorInput input) {
        return registerDoctor.execute(user.toCurrentUser(), new RegisterDoctorUseCase.Command(
                input.name(), input.crm(), input.specialty(), input.username(), input.password()));
    }

    public record CreatePatientInput(String name, String email, String phone, String username, String password) {

        @Override
        public String toString() {
            return "CreatePatientInput[name=" + name + ", email=" + email + ", username=" + username + "]";
        }
    }

    public record CreateDoctorInput(String name, String crm, String specialty, String username, String password) {

        @Override
        public String toString() {
            return "CreateDoctorInput[name=" + name + ", crm=" + crm + ", username=" + username + "]";
        }
    }
}
