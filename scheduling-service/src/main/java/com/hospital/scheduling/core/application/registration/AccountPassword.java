package com.hospital.scheduling.core.application.registration;

import com.hospital.scheduling.core.domain.exception.DomainValidationException;

/** Regra da senha de uma conta nova, conferida antes de gerar o hash. */
final class AccountPassword {

    static final int MIN_LENGTH = 8;
    static final int MAX_LENGTH = 72;

    private AccountPassword() {
    }

    /** O BCrypt só considera os primeiros 72 bytes da senha, por isso o limite. */
    static void validate(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw new DomainValidationException("A senha deve ter pelo menos " + MIN_LENGTH + " caracteres.");
        }
        if (password.length() > MAX_LENGTH) {
            throw new DomainValidationException("A senha deve ter no máximo " + MAX_LENGTH + " caracteres.");
        }
    }
}
