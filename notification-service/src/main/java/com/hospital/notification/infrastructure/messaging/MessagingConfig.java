package com.hospital.notification.infrastructure.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Filas deste serviço no RabbitMQ.
 * <ul>
 *   <li>{@code notification.appointments}: recebe todos os eventos de consulta do exchange
 *       {@code hospital.appointments} (routing key {@code appointment.#}).</li>
 *   <li>{@code notification.appointments.dlq}: mensagens que falharam em todas as tentativas
 *       vêm para cá pelo exchange de mensagens mortas, em vez de se perderem ou travarem a fila.</li>
 * </ul>
 * O exchange principal também é declarado aqui (com os mesmos parâmetros do agendamento), para
 * que este serviço possa subir antes do outro.
 */
@Configuration
public class MessagingConfig {

    @Bean
    TopicExchange appointmentsExchange(@Value("${app.messaging.appointments-exchange}") String name) {
        return ExchangeBuilder.topicExchange(name).durable(true).build();
    }

    @Bean
    DirectExchange deadLetterExchange(@Value("${app.messaging.dead-letter-exchange}") String name) {
        return ExchangeBuilder.directExchange(name).durable(true).build();
    }

    @Bean
    Queue notificationQueue(@Value("${app.messaging.queue}") String name,
                            @Value("${app.messaging.dead-letter-exchange}") String deadLetterExchange,
                            @Value("${app.messaging.dead-letter-queue}") String deadLetterQueue) {
        return QueueBuilder.durable(name)
                .deadLetterExchange(deadLetterExchange)
                .deadLetterRoutingKey(deadLetterQueue)
                .build();
    }

    @Bean
    Queue deadLetterQueue(@Value("${app.messaging.dead-letter-queue}") String name) {
        return QueueBuilder.durable(name).build();
    }

    @Bean
    Binding notificationBinding(Queue notificationQueue, TopicExchange appointmentsExchange) {
        return BindingBuilder.bind(notificationQueue).to(appointmentsExchange).with("appointment.#");
    }

    @Bean
    Binding deadLetterBinding(Queue deadLetterQueue, DirectExchange deadLetterExchange,
                              @Value("${app.messaging.dead-letter-queue}") String name) {
        return BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(name);
    }

    /** Converte o JSON da mensagem no tipo do parâmetro do listener, com o ObjectMapper do Spring Boot. */
    @Bean
    MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
