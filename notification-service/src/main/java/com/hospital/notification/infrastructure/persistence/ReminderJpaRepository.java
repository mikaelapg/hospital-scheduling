package com.hospital.notification.infrastructure.persistence;

import com.hospital.notification.core.domain.ReminderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface ReminderJpaRepository extends JpaRepository<ReminderEntity, Long> {

    List<ReminderEntity> findByStatusAndRemindAtLessThanEqualAndScheduledAtAfterOrderByRemindAtAsc(
            ReminderStatus status, LocalDateTime remindAtLimit, LocalDateTime scheduledAfter, Pageable pageable);
}
