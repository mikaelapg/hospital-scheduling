package com.hospital.scheduling.core.gateway;

import com.hospital.scheduling.core.domain.doctor.Doctor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Porta de persistência dos médicos. */
public interface DoctorGateway {

    Doctor save(Doctor doctor);

    Optional<Doctor> findById(Long id);

    boolean existsById(Long id);

    /** Busca vários de uma vez; ids que não existem são ignorados. */
    List<Doctor> findAllByIds(Collection<Long> ids);

    /** Todos, em ordem alfabética de nome. */
    List<Doctor> findAll();

    boolean existsByCrm(String crm);
}
