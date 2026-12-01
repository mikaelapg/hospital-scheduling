package com.hospital.scheduling.infrastructure.graphql;

import com.hospital.scheduling.core.application.appointment.AppointmentFilter;
import com.hospital.scheduling.core.application.appointment.GetAppointmentUseCase;
import com.hospital.scheduling.core.application.appointment.ListPatientAppointmentsUseCase;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.core.domain.doctor.Doctor;
import com.hospital.scheduling.core.domain.patient.Patient;
import com.hospital.scheduling.core.gateway.DoctorGateway;
import com.hospital.scheduling.core.gateway.PatientGateway;
import com.hospital.scheduling.infrastructure.security.AuthenticatedUser;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Queries de consultas. As regras de acesso ficam nos casos de uso; aqui só se traduz GraphQL
 * para chamadas a eles.
 * <p>
 * Paciente e médico de cada consulta são carregados com {@code @BatchMapping}: uma lista de 20
 * consultas faz uma busca de pacientes e uma de médicos, e não 20 de cada (o problema N+1).
 */
@Controller
public class AppointmentQueryController {

    private final ListPatientAppointmentsUseCase listPatientAppointments;
    private final GetAppointmentUseCase getAppointment;
    private final PatientGateway patientGateway;
    private final DoctorGateway doctorGateway;

    public AppointmentQueryController(ListPatientAppointmentsUseCase listPatientAppointments,
                                      GetAppointmentUseCase getAppointment,
                                      PatientGateway patientGateway, DoctorGateway doctorGateway) {
        this.listPatientAppointments = listPatientAppointments;
        this.getAppointment = getAppointment;
        this.patientGateway = patientGateway;
        this.doctorGateway = doctorGateway;
    }

    @QueryMapping
    public List<Appointment> patientAppointments(@AuthenticationPrincipal AuthenticatedUser user,
                                                 @Argument Long patientId, @Argument AppointmentFilter filter) {
        return listPatientAppointments.execute(user.toCurrentUser(), patientId, filter);
    }

    @QueryMapping
    public Appointment appointment(@AuthenticationPrincipal AuthenticatedUser user, @Argument Long id) {
        return getAppointment.execute(user.toCurrentUser(), id);
    }

    @BatchMapping(typeName = "Appointment")
    public Map<Appointment, Patient> patient(List<Appointment> appointments) {
        Map<Long, Patient> byId = patientGateway.findAllByIds(
                        appointments.stream().map(Appointment::getPatientId).distinct().toList())
                .stream().collect(Collectors.toMap(Patient::getId, Function.identity()));
        return appointments.stream().collect(Collectors.toMap(Function.identity(),
                appointment -> byId.get(appointment.getPatientId())));
    }

    @BatchMapping(typeName = "Appointment")
    public Map<Appointment, Doctor> doctor(List<Appointment> appointments) {
        Map<Long, Doctor> byId = doctorGateway.findAllByIds(
                        appointments.stream().map(Appointment::getDoctorId).distinct().toList())
                .stream().collect(Collectors.toMap(Doctor::getId, Function.identity()));
        return appointments.stream().collect(Collectors.toMap(Function.identity(),
                appointment -> byId.get(appointment.getDoctorId())));
    }
}
