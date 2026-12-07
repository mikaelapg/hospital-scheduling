package com.hospital.notification.infrastructure.persistence;

import com.hospital.notification.core.domain.NotificationStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationJpaRepository extends JpaRepository<NotificationEntity, Long> {

    List<NotificationEntity> findByStatusOrderByCreatedAtAsc(NotificationStatus status, Pageable pageable);
}
