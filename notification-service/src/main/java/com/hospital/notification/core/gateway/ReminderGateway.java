package com.hospital.notification.core.gateway;

import com.hospital.notification.core.domain.AppointmentReminder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Porta de persistência dos lembretes. */
public interface ReminderGateway {

    Optional<AppointmentReminder> findByAppointmentId(Long appointmentId);

    AppointmentReminder save(AppointmentReminder reminder);

    /**
     * Lembretes pendentes cuja hora de envio já chegou ({@code remindAt <= now}) e cuja consulta
     * ainda não aconteceu ({@code scheduledAt > now}), dos mais antigos para os mais novos.
     */
    List<AppointmentReminder> findDue(LocalDateTime now, int limit);
}
