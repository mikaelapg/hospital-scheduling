package com.hospital.scheduling.infrastructure.graphql;

import com.hospital.scheduling.core.domain.exception.DomainValidationException;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

/** Lê as datas recebidas como texto no GraphQL, no formato ISO-8601: 2026-12-10T14:30. */
final class DateTimeArgument {

    private DateTimeArgument() {
    }

    /** @return a data lida, ou {@code null} se o texto for {@code null} */
    static LocalDateTime parse(String value) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new DomainValidationException(
                    "Data e hora inválidas: '" + value + "'. Use o formato 2026-12-10T14:30.");
        }
    }
}
