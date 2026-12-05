package com.hospital.notification.core.application;

/** A mensagem não tem os dados mínimos para ser processada. Tentar de novo não adianta. */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message) {
        super(message);
    }
}
