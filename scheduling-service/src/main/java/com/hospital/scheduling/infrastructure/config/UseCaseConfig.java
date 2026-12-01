package com.hospital.scheduling.infrastructure.config;

import com.hospital.scheduling.core.application.appointment.GetAppointmentUseCase;
import com.hospital.scheduling.core.application.appointment.ListPatientAppointmentsUseCase;
import com.hospital.scheduling.core.gateway.AppointmentGateway;
import com.hospital.scheduling.core.gateway.PatientGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Monta os casos de uso. Eles são classes Java simples, sem anotações do Spring: é aqui, na
 * infraestrutura, que ganham as implementações das portas.
 */
@Configuration
public class UseCaseConfig {

    /** O "agora" do sistema, no fuso configurado em {@code app.time-zone}. */
    @Bean
    Clock clock(@Value("${app.time-zone}") String timeZone) {
        return Clock.system(ZoneId.of(timeZone));
    }

    @Bean
    ListPatientAppointmentsUseCase listPatientAppointmentsUseCase(AppointmentGateway appointmentGateway,
                                                                  PatientGateway patientGateway, Clock clock) {
        return new ListPatientAppointmentsUseCase(appointmentGateway, patientGateway, clock);
    }

    @Bean
    GetAppointmentUseCase getAppointmentUseCase(AppointmentGateway appointmentGateway) {
        return new GetAppointmentUseCase(appointmentGateway);
    }
}
