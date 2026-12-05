package com.hospital.notification.infrastructure.persistence;

import com.hospital.notification.core.gateway.ProcessedEventGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Marca o evento com um único INSERT ... ON CONFLICT DO NOTHING: se duas cópias da mesma
 * mensagem chegarem ao mesmo tempo, o banco deixa só uma entrar, sem precisar de "consulta e
 * depois insere".
 */
@Component
public class ProcessedEventJdbcGateway implements ProcessedEventGateway {

    private final JdbcTemplate jdbc;

    public ProcessedEventJdbcGateway(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public boolean markProcessed(UUID eventId) {
        return jdbc.update("""
                INSERT INTO processed_events (event_id, processed_at) VALUES (?, now())
                ON CONFLICT (event_id) DO NOTHING
                """, eventId) == 1;
    }
}
