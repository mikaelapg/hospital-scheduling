package com.hospital.scheduling.core.application.appointment;

import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.security.CurrentUser;

/** Regra do histórico clínico: só médicos registram e editam as anotações de uma consulta. */
final class DoctorOnly {

    private DoctorOnly() {
    }

    static void check(CurrentUser user) {
        if (!user.isDoctor()) {
            throw new ForbiddenOperationException("Só médicos podem registrar ou editar o histórico clínico.");
        }
    }
}
