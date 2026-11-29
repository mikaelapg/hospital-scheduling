package com.hospital.scheduling.core.domain.user;

import com.hospital.scheduling.core.domain.exception.DomainValidationException;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Conta de acesso ao sistema.
 * <p>
 * O perfil define a que cadastro a conta se liga: a conta de paciente aponta para o paciente
 * (é assim que o sistema sabe quais consultas são "dele"), a de médico aponta para o médico,
 * e a de enfermeiro não aponta para nenhum. A mesma regra está no banco, numa CHECK constraint.
 * <p>
 * O login é guardado em minúsculas, para que {@code Mariana.Klein} e {@code mariana.klein}
 * sejam a mesma conta. A senha chega aqui já como hash: o domínio nunca vê a senha em texto.
 */
public final class UserAccount {

    public static final int USERNAME_MIN_LENGTH = 3;
    public static final int USERNAME_MAX_LENGTH = 60;

    private static final Pattern USERNAME = Pattern.compile("^[a-z0-9._-]+$");

    private final Long id;
    private final String username;
    private final String passwordHash;
    private final Role role;
    private final Long patientId;
    private final Long doctorId;

    private UserAccount(Long id, String username, String passwordHash, Role role, Long patientId, Long doctorId) {
        this.id = id;
        this.username = validUsername(username);
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new DomainValidationException("O hash da senha é obrigatório.");
        }
        this.passwordHash = passwordHash;
        if (role == null) {
            throw new DomainValidationException("O perfil do usuário é obrigatório.");
        }
        this.role = role;
        this.patientId = patientId;
        this.doctorId = doctorId;
        validateProfileLink();
    }

    public static UserAccount forPatient(String username, String passwordHash, Long patientId) {
        return new UserAccount(null, username, passwordHash, Role.PATIENT, patientId, null);
    }

    public static UserAccount forDoctor(String username, String passwordHash, Long doctorId) {
        return new UserAccount(null, username, passwordHash, Role.DOCTOR, null, doctorId);
    }

    public static UserAccount forNurse(String username, String passwordHash) {
        return new UserAccount(null, username, passwordHash, Role.NURSE, null, null);
    }

    /** Reconstrói uma conta que já existe, por exemplo ao ler do banco. */
    public static UserAccount restore(Long id, String username, String passwordHash, Role role,
                                      Long patientId, Long doctorId) {
        Objects.requireNonNull(id, "Uma conta existente precisa de id.");
        return new UserAccount(id, username, passwordHash, role, patientId, doctorId);
    }

    /** Normaliza um login digitado para a forma em que é guardado. */
    public static String normalizeUsername(String username) {
        return username == null ? null : username.trim().toLowerCase(Locale.ROOT);
    }

    private void validateProfileLink() {
        boolean valid = switch (role) {
            case PATIENT -> patientId != null && doctorId == null;
            case DOCTOR -> doctorId != null && patientId == null;
            case NURSE -> patientId == null && doctorId == null;
        };
        if (!valid) {
            throw new DomainValidationException(switch (role) {
                case PATIENT -> "A conta de paciente precisa estar ligada a um paciente, e só a ele.";
                case DOCTOR -> "A conta de médico precisa estar ligada a um médico, e só a ele.";
                case NURSE -> "A conta de enfermeiro não se liga a paciente nem a médico.";
            });
        }
    }

    private static String validUsername(String value) {
        String username = normalizeUsername(value);
        if (username == null || username.isEmpty()) {
            throw new DomainValidationException("O login é obrigatório.");
        }
        if (username.length() < USERNAME_MIN_LENGTH || username.length() > USERNAME_MAX_LENGTH) {
            throw new DomainValidationException("O login deve ter entre " + USERNAME_MIN_LENGTH
                    + " e " + USERNAME_MAX_LENGTH + " caracteres.");
        }
        if (!USERNAME.matcher(username).matches()) {
            throw new DomainValidationException(
                    "O login só pode ter letras sem acento, números, ponto, hífen e sublinhado.");
        }
        return username;
    }

    public Long getId() {
        return id;
    }

    /** Login em minúsculas. */
    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    /** Paciente da conta; preenchido só no perfil {@link Role#PATIENT}. */
    public Long getPatientId() {
        return patientId;
    }

    /** Médico da conta; preenchido só no perfil {@link Role#DOCTOR}. */
    public Long getDoctorId() {
        return doctorId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UserAccount other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    /** Não inclui o hash da senha, para que ele não vá parar em logs. */
    @Override
    public String toString() {
        return "UserAccount[id=" + id + ", username=" + username + ", role=" + role + "]";
    }
}
