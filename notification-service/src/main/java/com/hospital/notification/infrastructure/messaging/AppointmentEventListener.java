package com.hospital.notification.infrastructure.messaging;

import com.hospital.notification.core.application.HandleAppointmentEventUseCase;
import com.hospital.notification.core.domain.AppointmentEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Recebe os eventos de consulta. Uma exceção aqui faz a mensagem ser tentada de novo
 * (spring.rabbitmq.listener.simple.retry) e, se continuar falhando, ir para a DLQ.
 */
@Component
public class AppointmentEventListener {

    private static final Logger log = LoggerFactory.getLogger(AppointmentEventListener.class);

    private final HandleAppointmentEventUseCase handleAppointmentEvent;

    public AppointmentEventListener(HandleAppointmentEventUseCase handleAppointmentEvent) {
        this.handleAppointmentEvent = handleAppointmentEvent;
    }

    @RabbitListener(queues = "${app.messaging.queue}")
    public void onAppointmentEvent(AppointmentEvent event) {
        HandleAppointmentEventUseCase.Outcome outcome = handleAppointmentEvent.execute(event);
        log.info("Evento {} {} da consulta {}: {}", event.eventId(), event.type(), event.appointmentId(), outcome);
    }
}
