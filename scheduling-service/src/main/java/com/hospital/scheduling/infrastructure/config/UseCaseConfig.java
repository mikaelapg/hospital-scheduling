package com.hospital.scheduling.infrastructure.config;

import com.hospital.scheduling.core.application.appointment.CancelAppointmentUseCase;
import com.hospital.scheduling.core.application.appointment.CompleteAppointmentUseCase;
import com.hospital.scheduling.core.application.appointment.GetAppointmentUseCase;
import com.hospital.scheduling.core.application.appointment.ListPatientAppointmentsUseCase;
import com.hospital.scheduling.core.application.appointment.RescheduleAppointmentUseCase;
import com.hospital.scheduling.core.application.appointment.ScheduleAppointmentUseCase;
import com.hospital.scheduling.core.application.appointment.UpdateClinicalNotesUseCase;
import com.hospital.scheduling.core.gateway.AppointmentGateway;
import com.hospital.scheduling.core.gateway.DoctorGateway;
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

    @Bean
    ScheduleAppointmentUseCase scheduleAppointmentUseCase(AppointmentGateway appointmentGateway,
                                                          PatientGateway patientGateway,
                                                          DoctorGateway doctorGateway, Clock clock) {
        return new ScheduleAppointmentUseCase(appointmentGateway, patientGateway, doctorGateway, clock);
    }

    @Bean
    RescheduleAppointmentUseCase rescheduleAppointmentUseCase(AppointmentGateway appointmentGateway,
                                                              DoctorGateway doctorGateway, Clock clock) {
        return new RescheduleAppointmentUseCase(appointmentGateway, doctorGateway, clock);
    }

    @Bean
    CancelAppointmentUseCase cancelAppointmentUseCase(AppointmentGateway appointmentGateway) {
        return new CancelAppointmentUseCase(appointmentGateway);
    }

    @Bean
    CompleteAppointmentUseCase completeAppointmentUseCase(AppointmentGateway appointmentGateway, Clock clock) {
        return new CompleteAppointmentUseCase(appointmentGateway, clock);
    }

    @Bean
    UpdateClinicalNotesUseCase updateClinicalNotesUseCase(AppointmentGateway appointmentGateway) {
        return new UpdateClinicalNotesUseCase(appointmentGateway);
    }
}
