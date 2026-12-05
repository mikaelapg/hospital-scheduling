package com.hospital.scheduling.infrastructure.messaging;

import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Declara o exchange dos eventos de consulta. É do tipo topic: cada serviço interessado cria a
 * própria fila e escolhe o que recebe pela routing key ({@code appointment.#} para tudo,
 * {@code appointment.cancelled} só para cancelamentos). Este serviço não conhece as filas.
 */
@Configuration
@EnableScheduling
public class MessagingConfig {

    @Bean
    TopicExchange appointmentsExchange(@Value("${app.messaging.appointments-exchange}") String name) {
        return ExchangeBuilder.topicExchange(name).durable(true).build();
    }
}
