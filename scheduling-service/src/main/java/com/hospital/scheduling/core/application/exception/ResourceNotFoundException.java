package com.hospital.scheduling.core.application.exception;

/** O registro pedido não existe. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
