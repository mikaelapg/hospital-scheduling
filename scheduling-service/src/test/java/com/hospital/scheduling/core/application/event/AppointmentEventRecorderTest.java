package com.hospital.scheduling.core.application.event;

import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.domain.appointment.AppointmentStatus;
import com.hospital.scheduling.core.domain.doctor.Doctor;
import com.hospital.scheduling.core.domain.patient.Patient;
import com.hospital.scheduling.core.gateway.AppointmentEventPublisher;
import com.hospital.scheduling.core.gateway.DoctorGateway;
import com.hospital.scheduling.core.gateway.PatientGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentEventRecorderTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T18:00:00Z"), ZoneId.of("America/Sao_Paulo"));

    @Mock
    private PatientGateway patientGateway;

    @Mock
    private DoctorGateway doctorGateway;

    @Mock
    private AppointmentEventPublisher publisher;

    @Test
    void montaOEventoComPacienteMedicoEConsultaSemAnotacoesClinicas() {
        when(patientGateway.findById(5L)).thenReturn(Optional.of(
                Patient.restore(5L, "Mariana Klein", "mariana.klein@email.com", "(51) 99876-1234")));
        when(doctorGateway.findById(1L)).thenReturn(Optional.of(
                Doctor.restore(1L, "Dra. Helena Becker", "123456/RS", "Cardiologia")));
        Appointment appointment = Appointment.restore(7L, 5L, 1L, LocalDateTime.of(2026, 12, 10, 14, 30),
                "Retorno", AppointmentStatus.SCHEDULED, null);

        new AppointmentEventRecorder(patientGateway, doctorGateway, publisher, CLOCK)
                .record(AppointmentEventType.SCHEDULED, appointment);

        ArgumentCaptor<AppointmentEvent> captor = ArgumentCaptor.forClass(AppointmentEvent.class);
        verify(publisher).publish(captor.capture());
        AppointmentEvent event = captor.getValue();
        assertThat(event.eventId()).isNotNull();
        assertThat(event.type()).isEqualTo(AppointmentEventType.SCHEDULED);
        assertThat(event.appointmentId()).isEqualTo(7L);
        assertThat(event.patientName()).isEqualTo("Mariana Klein");
        assertThat(event.patientEmail()).isEqualTo("mariana.klein@email.com");
        assertThat(event.doctorName()).isEqualTo("Dra. Helena Becker");
        assertThat(event.scheduledAt()).isEqualTo(LocalDateTime.of(2026, 12, 10, 14, 30));
        assertThat(event.occurredAt().toInstant()).isEqualTo(Instant.parse("2026-12-05T18:00:00Z"));
    }

    @Test
    void routingKeyEmMinusculas() {
        assertThat(AppointmentEventType.SCHEDULED.routingKey()).isEqualTo("appointment.scheduled");
        assertThat(AppointmentEventType.CANCELLED.routingKey()).isEqualTo("appointment.cancelled");
    }
}
