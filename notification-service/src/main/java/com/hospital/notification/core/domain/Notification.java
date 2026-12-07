package com.hospital.notification.core.domain;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Um aviso para o paciente, na fila de envio. Fica guardado depois de enviado: é também o
 * histórico do que cada paciente recebeu.
 */
public final class Notification {

    private final Long id;
    private final Long appointmentId;
    private final NotificationKind kind;
    private final String recipient;
    private final String subject;
    private final String body;
    private final NotificationStatus status;
    private final int attempts;
    private final String lastError;
    private final LocalDateTime createdAt;
    private final LocalDateTime sentAt;

    public Notification(Long id, Long appointmentId, NotificationKind kind, String recipient, String subject,
                        String body, NotificationStatus status, int attempts, String lastError,
                        LocalDateTime createdAt, LocalDateTime sentAt) {
        this.id = id;
        this.appointmentId = Objects.requireNonNull(appointmentId, "appointmentId");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.recipient = Objects.requireNonNull(recipient, "recipient");
        this.subject = Objects.requireNonNull(subject, "subject");
        this.body = Objects.requireNonNull(body, "body");
        this.status = Objects.requireNonNull(status, "status");
        this.attempts = attempts;
        this.lastError = lastError;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.sentAt = sentAt;
    }

    /** Aviso novo, ainda não enviado. */
    public static Notification pending(Long appointmentId, NotificationKind kind, String recipient, String subject,
                                       String body, LocalDateTime createdAt) {
        return new Notification(null, appointmentId, kind, recipient, subject, body, NotificationStatus.PENDING,
                0, null, createdAt, null);
    }

    public Notification markSent(LocalDateTime when) {
        return new Notification(id, appointmentId, kind, recipient, subject, body, NotificationStatus.SENT,
                attempts + 1, null, createdAt, when);
    }

    /**
     * Registra uma tentativa que falhou. Continua pendente até esgotar as tentativas; aí fica
     * {@link NotificationStatus#FAILED} e não é mais tentado.
     */
    public Notification markAttemptFailed(String error, int maxAttempts) {
        int made = attempts + 1;
        NotificationStatus next = made >= maxAttempts ? NotificationStatus.FAILED : NotificationStatus.PENDING;
        return new Notification(id, appointmentId, kind, recipient, subject, body, next, made, error, createdAt, null);
    }

    public Long getId() {
        return id;
    }

    public Long getAppointmentId() {
        return appointmentId;
    }

    public NotificationKind getKind() {
        return kind;
    }

    public String getRecipient() {
        return recipient;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }
}
