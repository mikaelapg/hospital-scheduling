package com.hospital.scheduling.infrastructure.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Publica no RabbitMQ os eventos pendentes da tabela de saída.
 * <p>
 * Para cada evento: envia, espera o broker confirmar que recebeu e só então marca como
 * publicado. Se o broker estiver fora do ar, para o lote e tenta de novo na próxima rodada; os
 * eventos não se perdem, porque continuam na tabela.
 * <p>
 * A entrega é "pelo menos uma vez": se o serviço cair entre a confirmação do broker e a
 * gravação do {@code published_at}, o evento sai de novo na próxima rodada. Por isso o id da
 * mensagem é o {@code eventId}, e o consumidor descarta os repetidos.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final long CONFIRM_TIMEOUT_MS = 5_000;

    private final OutboxEventJpaRepository repository;
    private final RabbitTemplate rabbitTemplate;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final String exchange;
    private final int batchSize;

    public OutboxRelay(OutboxEventJpaRepository repository, RabbitTemplate rabbitTemplate,
                       PlatformTransactionManager transactionManager, Clock clock,
                       @Value("${app.messaging.appointments-exchange}") String exchange,
                       @Value("${app.outbox.batch-size}") int batchSize) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.exchange = exchange;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${app.outbox.relay-interval-ms}")
    public void publishPending() {
        transactionTemplate.executeWithoutResult(status -> {
            List<OutboxEventEntity> pending = repository.lockPending(batchSize);
            for (OutboxEventEntity event : pending) {
                try {
                    send(event);
                    event.markPublished(LocalDateTime.now(clock));
                } catch (AmqpException e) {
                    log.warn("Não foi possível publicar o evento {} ({}); nova tentativa na próxima rodada: {}",
                            event.getId(), event.getRoutingKey(), e.getMessage());
                    break;
                }
            }
        });
    }

    private void send(OutboxEventEntity event) {
        Message message = MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .setMessageId(event.getId().toString())
                .setType(event.getEventType())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        rabbitTemplate.invoke(operations -> {
            operations.send(exchange, event.getRoutingKey(), message);
            operations.waitForConfirmsOrDie(CONFIRM_TIMEOUT_MS);
            return null;
        });
    }
}
