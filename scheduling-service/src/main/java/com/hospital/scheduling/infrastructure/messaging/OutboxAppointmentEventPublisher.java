package com.hospital.scheduling.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospital.scheduling.core.application.event.AppointmentEvent;
import com.hospital.scheduling.core.gateway.AppointmentEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Grava o evento na tabela de saída. Exige uma transação aberta ({@code MANDATORY}): chamado
 * fora da transação do caso de uso, o evento poderia ficar gravado sem a consulta, ou o contrário.
 */
@Component
public class OutboxAppointmentEventPublisher implements AppointmentEventPublisher {

    private final OutboxEventJpaRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxAppointmentEventPublisher(OutboxEventJpaRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(AppointmentEvent event) {
        repository.save(new OutboxEventEntity(event.eventId(), event.appointmentId(), event.type().name(),
                event.type().routingKey(), toJson(event), event.occurredAt().toLocalDateTime()));
    }

    private String toJson(AppointmentEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Não foi possível serializar o evento " + event.eventId(), e);
        }
    }
}
