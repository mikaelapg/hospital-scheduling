package com.hospital.scheduling.infrastructure.messaging;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxEventJpaRepository extends JpaRepository<OutboxEventEntity, UUID> {

    /**
     * Pega um lote de eventos pendentes e trava as linhas até o fim da transação.
     * O {@code SKIP LOCKED} faz com que duas instâncias do serviço rodando juntas peguem lotes
     * diferentes, em vez de publicar o mesmo evento duas vezes.
     */
    @Query(value = """
            SELECT * FROM outbox_events
            WHERE published_at IS NULL
            ORDER BY created_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEventEntity> lockPending(@Param("limit") int limit);

    List<OutboxEventEntity> findByAppointmentIdOrderByCreatedAt(Long appointmentId);
}
