package com.hospital.scheduling.core.application.exception;

/** Já existe um registro com o dado que precisa ser único (e-mail, CRM, login). */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
