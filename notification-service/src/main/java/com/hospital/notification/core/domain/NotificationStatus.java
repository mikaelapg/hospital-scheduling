package com.hospital.notification.core.domain;

/** Situação de um aviso na fila de envio. */
public enum NotificationStatus {
    /** Esperando para ser enviado (ou para uma nova tentativa). */
    PENDING,
    /** Enviado. */
    SENT,
    /** Não foi enviado depois de todas as tentativas. */
    FAILED
}
