-- Tabela de saída (padrão outbox) dos eventos de consulta.
-- O caso de uso grava a consulta e o evento na mesma transação; depois, um processo separado
-- lê os eventos ainda não publicados, envia ao RabbitMQ e marca published_at. Assim, se o
-- broker estiver fora do ar, a consulta é gravada mesmo assim e o evento sai quando ele voltar.
CREATE TABLE outbox_events (
    id             UUID         PRIMARY KEY,
    appointment_id BIGINT       NOT NULL,
    event_type     VARCHAR(20)  NOT NULL,
    routing_key    VARCHAR(60)  NOT NULL,
    payload        TEXT         NOT NULL,
    created_at     TIMESTAMP    NOT NULL,
    published_at   TIMESTAMP
);

-- O publicador só procura os pendentes, em ordem de criação.
CREATE INDEX idx_outbox_events_pending ON outbox_events (created_at) WHERE published_at IS NULL;
