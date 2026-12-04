package com.hospital.scheduling.core.application.registration;

import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.patient.Patient;
import com.hospital.scheduling.core.gateway.PatientGateway;

import java.util.List;

/** Lista de pacientes, para a equipe escolher quem agendar. Pacientes não veem os outros pacientes. */
public class ListPatientsUseCase {

    private final PatientGateway patientGateway;

    public ListPatientsUseCase(PatientGateway patientGateway) {
        this.patientGateway = patientGateway;
    }

    public List<Patient> execute(CurrentUser user) {
        if (!user.isStaff()) {
            throw new ForbiddenOperationException("Só médicos e enfermeiros podem ver a lista de pacientes.");
        }
        return patientGateway.findAll();
    }
}
