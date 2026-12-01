package com.hospital.scheduling.infrastructure.security;

import com.hospital.scheduling.core.application.security.CurrentUser;
import com.hospital.scheduling.core.domain.user.Role;
import com.hospital.scheduling.core.domain.user.UserAccount;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Usuário autenticado, como o Spring Security o enxerga.
 * <p>
 * Além do login e do perfil, carrega o paciente ou o médico ligado à conta. É daqui que as
 * regras de acesso tiram o "quem é você": um paciente vê as consultas do {@link #getPatientId()}
 * da própria conta, e nunca de um id recebido na requisição.
 * <p>
 * O perfil vira a autoridade {@code ROLE_DOCTOR}, {@code ROLE_NURSE} ou {@code ROLE_PATIENT},
 * que é o que {@code hasRole(...)} confere.
 */
public final class AuthenticatedUser implements UserDetails {

    private final Long id;
    private final String username;
    private final String passwordHash;
    private final Role role;
    private final Long patientId;
    private final Long doctorId;

    public AuthenticatedUser(UserAccount account) {
        this.id = account.getId();
        this.username = account.getUsername();
        this.passwordHash = account.getPasswordHash();
        this.role = account.getRole();
        this.patientId = account.getPatientId();
        this.doctorId = account.getDoctorId();
    }

    public Long getId() {
        return id;
    }

    public Role getRole() {
        return role;
    }

    public Long getPatientId() {
        return patientId;
    }

    public Long getDoctorId() {
        return doctorId;
    }

    /** O mesmo usuário, do jeito que os casos de uso o recebem. */
    public CurrentUser toCurrentUser() {
        return new CurrentUser(id, username, role, patientId, doctorId);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    /** Não inclui o hash da senha, para que ele não vá parar em logs. */
    @Override
    public String toString() {
        return "AuthenticatedUser[id=" + id + ", username=" + username + ", role=" + role + "]";
    }
}
