package com.hospital.scheduling.infrastructure.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/** Um evento esperando para ser publicado no RabbitMQ (ou já publicado, com {@code publishedAt}). */
@Entity
@Table(name = "outbox_events")
public class OutboxEventEntity {

    /** O mesmo {@code eventId} do evento: vai como id da mensagem, para o consumidor descartar repetidas. */
    @Id
    private UUID id;

    @Column(name = "appointment_id", nullable = false)
    private Long appointmentId;

    @Column(name = "event_type", nullable = false, length = 20)
    private String eventType;

    @Column(name = "routing_key", nullable = false, length = 60)
    private String routingKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    protected OutboxEventEntity() {
    }

    public OutboxEventEntity(UUID id, Long appointmentId, String eventType, String routingKey, String payload,
                             LocalDateTime createdAt) {
        this.id = id;
        this.appointmentId = appointmentId;
        this.eventType = eventType;
        this.routingKey = routingKey;
        this.payload = payload;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public Long getAppointmentId() {
        return appointmentId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getRoutingKey() {
        return routingKey;
    }

    public String getPayload() {
        return payload;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }

    public void markPublished(LocalDateTime when) {
        this.publishedAt = when;
    }
}
