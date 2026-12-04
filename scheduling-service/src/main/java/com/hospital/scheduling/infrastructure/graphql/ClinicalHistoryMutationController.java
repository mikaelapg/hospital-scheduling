package com.hospital.scheduling.infrastructure.graphql;

import com.hospital.scheduling.core.application.appointment.CompleteAppointmentUseCase;
import com.hospital.scheduling.core.application.appointment.UpdateClinicalNotesUseCase;
import com.hospital.scheduling.core.domain.appointment.Appointment;
import com.hospital.scheduling.infrastructure.security.AuthenticatedUser;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;

/** Mutations do histórico clínico: só médicos registram e editam as anotações das consultas. */
@Controller
@PreAuthorize("hasRole('DOCTOR')")
public class ClinicalHistoryMutationController {

    private final CompleteAppointmentUseCase completeAppointment;
    private final UpdateClinicalNotesUseCase updateClinicalNotes;

    public ClinicalHistoryMutationController(CompleteAppointmentUseCase completeAppointment,
                                             UpdateClinicalNotesUseCase updateClinicalNotes) {
        this.completeAppointment = completeAppointment;
        this.updateClinicalNotes = updateClinicalNotes;
    }

    @MutationMapping
    public Appointment completeAppointment(@AuthenticationPrincipal AuthenticatedUser user,
                                           @Argument Long id, @Argument String clinicalNotes) {
        return completeAppointment.execute(user.toCurrentUser(), id, clinicalNotes);
    }

    @MutationMapping
    public Appointment updateClinicalNotes(@AuthenticationPrincipal AuthenticatedUser user,
                                           @Argument Long id, @Argument String clinicalNotes) {
        return updateClinicalNotes.execute(user.toCurrentUser(), id, clinicalNotes);
    }
}
