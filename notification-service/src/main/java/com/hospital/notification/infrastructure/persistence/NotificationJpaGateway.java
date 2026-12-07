package com.hospital.notification.infrastructure.persistence;

import com.hospital.notification.core.domain.Notification;
import com.hospital.notification.core.domain.NotificationStatus;
import com.hospital.notification.core.gateway.NotificationGateway;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class NotificationJpaGateway implements NotificationGateway {

    private static final int LAST_ERROR_MAX_LENGTH = 500;

    private final NotificationJpaRepository repository;

    public NotificationJpaGateway(NotificationJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public Notification save(Notification notification) {
        NotificationEntity entity = notification.getId() == null
                ? new NotificationEntity()
                : repository.findById(notification.getId()).orElseThrow(() ->
                        new IllegalStateException("Aviso " + notification.getId() + " não existe para ser atualizado."));
        entity.setAppointmentId(notification.getAppointmentId());
        entity.setKind(notification.getKind());
        entity.setRecipient(notification.getRecipient());
        entity.setSubject(notification.getSubject());
        entity.setBody(notification.getBody());
        entity.setStatus(notification.getStatus());
        entity.setAttempts(notification.getAttempts());
        entity.setLastError(truncate(notification.getLastError()));
        entity.setCreatedAt(notification.getCreatedAt());
        entity.setSentAt(notification.getSentAt());
        return toDomain(repository.saveAndFlush(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Notification> findPending(int limit) {
        return repository.findByStatusOrderByCreatedAtAsc(NotificationStatus.PENDING, PageRequest.of(0, limit))
                .stream().map(NotificationJpaGateway::toDomain).toList();
    }

    private static String truncate(String error) {
        return error == null || error.length() <= LAST_ERROR_MAX_LENGTH ? error : error.substring(0, LAST_ERROR_MAX_LENGTH);
    }

    private static Notification toDomain(NotificationEntity e) {
        return new Notification(e.getId(), e.getAppointmentId(), e.getKind(), e.getRecipient(), e.getSubject(),
                e.getBody(), e.getStatus(), e.getAttempts(), e.getLastError(), e.getCreatedAt(), e.getSentAt());
    }
}
