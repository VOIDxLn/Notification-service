-- ============================================================
-- V1__init_notification_tables.sql
-- Esquema inicial del notification-service
-- ============================================================

CREATE TABLE IF NOT EXISTS notification_log (
    id              UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    correlation_id  VARCHAR(100)    NOT NULL,                 -- id de orden / ticket externo
    recipient_email VARCHAR(255)    NOT NULL,
    recipient_name  VARCHAR(255),
    notification_type VARCHAR(50)   NOT NULL,                 -- TICKET_PURCHASED, EVENT_REMINDER, etc.
    subject         VARCHAR(500)    NOT NULL,
    template_name   VARCHAR(100)    NOT NULL,
    status          VARCHAR(30)     NOT NULL DEFAULT 'PENDING', -- PENDING | SENT | FAILED | DEAD
    attempts        INTEGER         NOT NULL DEFAULT 0,
    max_attempts    INTEGER         NOT NULL DEFAULT 5,
    last_attempt_at TIMESTAMPTZ,
    next_retry_at   TIMESTAMPTZ,
    sent_at         TIMESTAMPTZ,
    error_message   TEXT,
    payload         JSONB,                                    -- cuerpo del evento original
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

-- Índices para trazabilidad y reintentos
CREATE INDEX idx_notification_status        ON notification_log (status);
CREATE INDEX idx_notification_correlation   ON notification_log (correlation_id);
CREATE INDEX idx_notification_next_retry    ON notification_log (next_retry_at) WHERE status = 'PENDING';
CREATE INDEX idx_notification_recipient     ON notification_log (recipient_email);
CREATE INDEX idx_notification_type          ON notification_log (notification_type);
CREATE INDEX idx_notification_created       ON notification_log (created_at DESC);

-- ============================================================
-- Trigger: actualizar updated_at automáticamente
-- ============================================================
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_notification_log_updated_at
    BEFORE UPDATE ON notification_log
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();
