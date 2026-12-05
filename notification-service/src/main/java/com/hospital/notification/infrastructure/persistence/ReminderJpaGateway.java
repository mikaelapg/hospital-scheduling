package com.hospital.notification.infrastructure.persistence;

import com.hospital.notification.core.domain.AppointmentReminder;
import com.hospital.notification.core.gateway.ReminderGateway;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
public class ReminderJpaGateway implements ReminderGateway {

    private final ReminderJpaRepository repository;

    public ReminderJpaGateway(ReminderJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AppointmentReminder> findByAppointmentId(Long appointmentId) {
        return repository.findById(appointmentId).map(ReminderJpaGateway::toDomain);
    }

    @Override
    @Transactional
    public AppointmentReminder save(AppointmentReminder reminder) {
        ReminderEntity entity = repository.findById(reminder.getAppointmentId()).orElseGet(() -> {
            ReminderEntity created = new ReminderEntity();
            created.setAppointmentId(reminder.getAppointmentId());
            return created;
        });
        entity.setPatientName(reminder.getPatientName());
        entity.setPatientEmail(reminder.getPatientEmail());
        entity.setDoctorName(reminder.getDoctorName());
        entity.setDoctorSpecialty(reminder.getDoctorSpecialty());
        entity.setScheduledAt(reminder.getScheduledAt());
        entity.setReason(reminder.getReason());
        entity.setStatus(reminder.getStatus());
        entity.setRemindAt(reminder.getRemindAt());
        entity.setSentAt(reminder.getSentAt());
        entity.setLastEventAt(reminder.getLastEventAt());
        return toDomain(repository.saveAndFlush(entity));
    }

    static AppointmentReminder toDomain(ReminderEntity e) {
        return new AppointmentReminder(e.getAppointmentId(), e.getPatientName(), e.getPatientEmail(),
                e.getDoctorName(), e.getDoctorSpecialty(), e.getScheduledAt(), e.getReason(), e.getStatus(),
                e.getRemindAt(), e.getSentAt(), e.getLastEventAt());
    }
}
