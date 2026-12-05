package com.hospital.scheduling.core.gateway;

import com.hospital.scheduling.core.application.event.AppointmentEvent;

/**
 * Porta para publicar os eventos de consulta.
 * <p>
 * Precisa ser chamada dentro da mesma transação que grava a consulta: a implementação grava o
 * evento numa tabela de saída (outbox), e não direto no broker, para que consulta e evento
 * fiquem gravados juntos ou nenhum dos dois.
 */
public interface AppointmentEventPublisher {

    void publish(AppointmentEvent event);
}
