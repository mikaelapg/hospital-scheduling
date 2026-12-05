package com.hospital.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Serviço de notificações. Não tem API: só consome os eventos de consulta que o serviço de
 * agendamento publica no RabbitMQ e cuida dos lembretes dos pacientes. Tem o próprio banco e não
 * acessa o banco do agendamento.
 */
@SpringBootApplication
public class NotificationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
