package com.hospital.scheduling.core.domain.user;

/**
 * Perfil de acesso de um usuário.
 * <ul>
 *   <li>{@code DOCTOR}: agenda e remarca consultas, vê e edita o histórico (anotações clínicas).</li>
 *   <li>{@code NURSE}: agenda e remarca consultas e vê o histórico, sem editar anotações.</li>
 *   <li>{@code PATIENT}: vê apenas as próprias consultas.</li>
 * </ul>
 */
public enum Role {
    DOCTOR,
    NURSE,
    PATIENT
}
