-- Fila de avisos ao paciente (confirmação, remarcação, cancelamento, lembrete). Depois de
-- enviados, os avisos continuam aqui: é o histórico do que cada paciente recebeu.
CREATE TABLE notifications (
    id             BIGSERIAL     PRIMARY KEY,
    appointment_id BIGINT        NOT NULL,
    kind           VARCHAR(20)   NOT NULL,
    recipient      VARCHAR(160)  NOT NULL,
    subject        VARCHAR(200)  NOT NULL,
    body           TEXT          NOT NULL,
    status         VARCHAR(20)   NOT NULL,
    attempts       INT           NOT NULL DEFAULT 0,
    last_error     VARCHAR(500),
    created_at     TIMESTAMP     NOT NULL,
    sent_at        TIMESTAMP,
    CONSTRAINT ck_notifications_kind CHECK (kind IN ('CONFIRMATION', 'RESCHEDULE', 'CANCELLATION', 'REMINDER')),
    CONSTRAINT ck_notifications_status CHECK (status IN ('PENDING', 'SENT', 'FAILED'))
);

CREATE INDEX idx_notifications_pending ON notifications (created_at) WHERE status = 'PENDING';
CREATE INDEX idx_notifications_appointment ON notifications (appointment_id);
