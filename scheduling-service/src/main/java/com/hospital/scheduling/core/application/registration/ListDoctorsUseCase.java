package com.hospital.scheduling.core.application.registration;

import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.doctor.Doctor;
import com.hospital.scheduling.core.gateway.DoctorGateway;

import java.util.List;

/** Lista de médicos. Qualquer usuário autenticado vê, inclusive pacientes: é o corpo clínico do hospital. */
public class ListDoctorsUseCase {

    private final DoctorGateway doctorGateway;

    public ListDoctorsUseCase(DoctorGateway doctorGateway) {
        this.doctorGateway = doctorGateway;
    }

    public List<Doctor> execute(CurrentUser user) {
        return doctorGateway.findAll();
    }
}
