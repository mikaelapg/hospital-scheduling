package com.hospital.scheduling.core.application.security;

import com.hospital.scheduling.core.domain.user.Role;

import java.util.Objects;

/**
 * Quem está fazendo a operação, do jeito que os casos de uso precisam saber.
 * <p>
 * Vem sempre da autenticação, nunca de um argumento da requisição. Os casos de uso decidem o
 * que cada perfil pode fazer olhando só para este objeto, sem depender do Spring Security.
 *
 * @param patientId paciente da conta; preenchido só no perfil {@link Role#PATIENT}
 * @param doctorId  médico da conta; preenchido só no perfil {@link Role#DOCTOR}
 */
public record CurrentUser(Long userId, String username, Role role, Long patientId, Long doctorId) {

    public CurrentUser {
        Objects.requireNonNull(role, "O perfil do usuário é obrigatório.");
    }

    public boolean isPatient() {
        return role == Role.PATIENT;
    }

    public boolean isDoctor() {
        return role == Role.DOCTOR;
    }

    public boolean isNurse() {
        return role == Role.NURSE;
    }

    /** Médicos e enfermeiros: a equipe que atende e pode ver o histórico de qualquer paciente. */
    public boolean isStaff() {
        return role == Role.DOCTOR || role == Role.NURSE;
    }
}
