package com.hospital.scheduling.infrastructure.web;

import com.hospital.scheduling.infrastructure.security.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Mostra quem está autenticado: serve para conferir login, senha e perfil. */
@RestController
@RequestMapping("/api/me")
public class MeController {

    @GetMapping
    public MeResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
        return new MeResponse(user.getUsername(), user.getRole().name(), user.getPatientId(), user.getDoctorId());
    }

    public record MeResponse(String username, String role, Long patientId, Long doctorId) {
    }
}
