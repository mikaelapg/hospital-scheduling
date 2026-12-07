package com.hospital.notification.core.gateway;

import com.hospital.notification.core.domain.Notification;

import java.util.List;

/** Porta da fila de avisos. */
public interface NotificationGateway {

    Notification save(Notification notification);

    /** Avisos pendentes, dos mais antigos para os mais novos. */
    List<Notification> findPending(int limit);
}
