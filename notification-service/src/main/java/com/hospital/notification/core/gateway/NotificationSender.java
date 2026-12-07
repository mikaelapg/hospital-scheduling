package com.hospital.notification.core.gateway;

/** Porta de envio dos avisos. A infraestrutura envia por e-mail; poderia ser SMS ou push. */
public interface NotificationSender {

    /** @throws RuntimeException se o envio falhar; o aviso continua na fila para nova tentativa */
    void send(String recipient, String subject, String body);
}
