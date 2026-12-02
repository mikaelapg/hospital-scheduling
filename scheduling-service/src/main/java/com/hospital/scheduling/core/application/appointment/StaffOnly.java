package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.security.CurrentUser;

/** Regra comum às operações de agenda: só médicos e enfermeiros podem fazê-las. */
final class StaffOnly {

    private StaffOnly() {
    }

    static void check(CurrentUser user) {
        if (!user.isStaff()) {
            throw new ForbiddenOperationException("Só médicos e enfermeiros podem agendar ou alterar consultas.");
        }
    }
}
