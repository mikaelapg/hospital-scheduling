package com.hospital.notification.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReminderJpaRepository extends JpaRepository<ReminderEntity, Long> {
}
