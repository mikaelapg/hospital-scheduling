package com.hospital.notification.core.gateway;

import java.util.UUID;

/** Registro dos eventos já processados, para descartar as mensagens repetidas. */
public interface ProcessedEventGateway {

    /**
     * Marca o evento como processado.
     *
     * @return {@code true} se é a primeira vez que o evento aparece; {@code false} se ele já
     * tinha sido processado (mensagem repetida)
     */
    boolean markProcessed(UUID eventId);
}
