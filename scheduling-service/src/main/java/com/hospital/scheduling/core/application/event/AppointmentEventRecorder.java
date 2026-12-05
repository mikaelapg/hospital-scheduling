package com.hospital.scheduling.core.application.event;

import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.domain.doctor.Doctor;
import com.hospital.scheduling.core.domain.patient.Patient;
import com.hospital.scheduling.core.gateway.AppointmentEventPublisher;
import com.hospital.scheduling.core.gateway.DoctorGateway;
import com.hospital.scheduling.core.gateway.PatientGateway;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Monta o evento de uma consulta, com os dados de paciente e médico, e o entrega ao publicador. */
public class AppointmentEventRecorder {

    private final PatientGateway patientGateway;
    private final DoctorGateway doctorGateway;
    private final AppointmentEventPublisher publisher;
    private final Clock clock;

    public AppointmentEventRecorder(PatientGateway patientGateway, DoctorGateway doctorGateway,
                                    AppointmentEventPublisher publisher, Clock clock) {
        this.patientGateway = patientGateway;
        this.doctorGateway = doctorGateway;
        this.publisher = publisher;
        this.clock = clock;
    }

    public void record(AppointmentEventType type, Appointment appointment) {
        Patient patient = patientGateway.findById(appointment.getPatientId()).orElseThrow(() ->
                new IllegalStateException("Paciente " + appointment.getPatientId() + " da consulta não existe."));
        Doctor doctor = doctorGateway.findById(appointment.getDoctorId()).orElseThrow(() ->
                new IllegalStateException("Médico " + appointment.getDoctorId() + " da consulta não existe."));
        publisher.publish(new AppointmentEvent(
                UUID.randomUUID(), type, appointment.getId(),
                patient.getId(), patient.getName(), patient.getEmail(),
                doctor.getId(), doctor.getName(), doctor.getSpecialty(),
                appointment.getScheduledAt(), appointment.getReason(), OffsetDateTime.now(clock)));
    }
}
