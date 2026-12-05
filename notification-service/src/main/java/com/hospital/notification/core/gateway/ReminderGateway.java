package com.hospital.notification.core.gateway;

import com.hospital.notification.core.domain.AppointmentReminder;

import java.util.Optional;

/** Porta de persistência dos lembretes. */
public interface ReminderGateway {

    Optional<AppointmentReminder> findByAppointmentId(Long appointmentId);

    AppointmentReminder save(AppointmentReminder reminder);
}
