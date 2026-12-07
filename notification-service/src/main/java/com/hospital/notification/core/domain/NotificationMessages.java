package com.hospital.notification.core.domain;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;

/** Textos dos avisos ao paciente, em português, montados a partir dos dados do lembrete. */
public final class NotificationMessages {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", Locale.forLanguageTag("pt-BR"));

    private NotificationMessages() {
    }

    /**
     * Monta o aviso do tipo pedido para a consulta do lembrete.
     *
     * @return vazio se o paciente não tem e-mail: não há para onde mandar
     */
    public static Optional<Notification> build(NotificationKind kind, AppointmentReminder reminder,
                                               LocalDateTime now) {
        if (reminder.getPatientEmail() == null || reminder.getPatientEmail().isBlank()) {
            return Optional.empty();
        }
        String when = DATE_TIME.format(reminder.getScheduledAt());
        String doctor = doctorDescription(reminder);
        String greeting = "Olá, " + firstName(reminder.getPatientName()) + "!\n\n";
        String signature = "\n\nHospital — Central de Agendamentos";

        String subject;
        String text;
        switch (kind) {
            case CONFIRMATION -> {
                subject = "Consulta agendada para " + when;
                text = "Sua consulta com " + doctor + " está agendada para " + when + "."
                        + reasonLine(reminder) + "\n\nVocê vai receber um lembrete antes da consulta.";
            }
            case RESCHEDULE -> {
                subject = "Consulta remarcada para " + when;
                text = "Sua consulta foi remarcada. A nova data é " + when + ", com " + doctor + "."
                        + reasonLine(reminder);
            }
            case CANCELLATION -> {
                subject = "Consulta de " + when + " cancelada";
                text = "Sua consulta com " + doctor + " marcada para " + when + " foi cancelada."
                        + "\n\nSe precisar, entre em contato com o hospital para agendar uma nova data.";
            }
            case REMINDER -> {
                subject = "Lembrete: consulta em " + when;
                text = "Lembramos que você tem consulta com " + doctor + " em " + when + "."
                        + reasonLine(reminder) + "\n\nChegue com 15 minutos de antecedência e traga um documento com foto.";
            }
            default -> throw new IllegalArgumentException("Tipo de aviso desconhecido: " + kind);
        }
        return Optional.of(Notification.pending(reminder.getAppointmentId(), kind, reminder.getPatientEmail(),
                subject, greeting + text + signature, now));
    }

    private static String doctorDescription(AppointmentReminder reminder) {
        String name = reminder.getDoctorName() == null ? "o médico" : reminder.getDoctorName();
        return reminder.getDoctorSpecialty() == null ? name : name + " (" + reminder.getDoctorSpecialty() + ")";
    }

    private static String reasonLine(AppointmentReminder reminder) {
        return reminder.getReason() == null || reminder.getReason().isBlank()
                ? "" : "\nMotivo: " + reminder.getReason() + ".";
    }

    private static String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "paciente";
        }
        return fullName.trim().split("\\s+")[0];
    }
}
