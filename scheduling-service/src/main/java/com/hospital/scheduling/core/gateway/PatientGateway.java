package com.hospital.scheduling.core.gateway;

import com.hospital.scheduling.core.domain.patient.Patient;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Porta de persistência dos pacientes. */
public interface PatientGateway {

    Patient save(Patient patient);

    Optional<Patient> findById(Long id);

    boolean existsById(Long id);

    /** Busca vários de uma vez; ids que não existem são ignorados. */
    List<Patient> findAllByIds(Collection<Long> ids);

    /** Todos, em ordem alfabética de nome. */
    List<Patient> findAll();

    boolean existsByEmail(String email);
}
