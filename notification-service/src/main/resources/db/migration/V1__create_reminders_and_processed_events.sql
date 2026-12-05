-- Eventos já processados. O id do evento é a chave: uma mensagem repetida não entra de novo.
CREATE TABLE processed_events (
    event_id     UUID      PRIMARY KEY,
    processed_at TIMESTAMP NOT NULL
);

-- Lembrete de cada consulta, com uma cópia dos dados que vieram no último evento.
CREATE TABLE appointment_reminders (
    appointment_id   BIGINT       PRIMARY KEY,
    patient_name     VARCHAR(120),
    patient_email    VARCHAR(160),
    doctor_name      VARCHAR(120),
    doctor_specialty VARCHAR(80),
    scheduled_at     TIMESTAMP    NOT NULL,
    reason           VARCHAR(500),
    status           VARCHAR(20)  NOT NULL,
    remind_at        TIMESTAMP    NOT NULL,
    sent_at          TIMESTAMP,
    last_event_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_appointment_reminders_status
        CHECK (status IN ('PENDING', 'SENT', 'CANCELLED', 'SKIPPED'))
);

-- O envio procura os lembretes pendentes cuja hora já chegou.
CREATE INDEX idx_appointment_reminders_due ON appointment_reminders (remind_at) WHERE status = 'PENDING';
