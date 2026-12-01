package com.hospital.scheduling.core.application.exception;

/**
 * O usuário está autenticado, mas o perfil dele não permite a operação, ou o registro não é
 * dele (um paciente tentando ver a consulta de outro, por exemplo).
 */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
