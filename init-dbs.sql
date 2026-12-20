CREATE USER sahels_app WITH PASSWORD 'sahels' NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;
CREATE USER sahels_clinic WITH PASSWORD 'sahels' NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;

CREATE DATABASE appointmentdb;

ALTER DATABASE clinicdb OWNER TO sahels_clinic;
GRANT ALL PRIVILEGES ON DATABASE clinicdb TO sahels_clinic;
GRANT ALL PRIVILEGES ON DATABASE appointmentdb TO sahels;
GRANT CONNECT ON DATABASE appointmentdb TO sahels_app;

\connect clinicdb
GRANT ALL ON SCHEMA public TO sahels_clinic;

\connect appointmentdb

CREATE TABLE IF NOT EXISTS appointment (
    id BIGSERIAL PRIMARY KEY,
    clinic_id BIGINT NOT NULL,
    doctor_id BIGINT NOT NULL,
    patient_name VARCHAR(255) NOT NULL,
    patient_phone VARCHAR(255) NOT NULL,
    starts_at TIMESTAMP NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'CONFIRMED',
    payment_status VARCHAR(40) NOT NULL DEFAULT 'UNPAID',
    payment_method VARCHAR(40) NOT NULL DEFAULT 'MADA',
    insurance_provider VARCHAR(100) NOT NULL DEFAULT 'نقدي / مدى',
    fee_amount INTEGER NOT NULL DEFAULT 200,
    vat_amount INTEGER NOT NULL DEFAULT 30,
    total_amount INTEGER NOT NULL DEFAULT 230,
    clinical_notes TEXT DEFAULT '',
    prescription TEXT DEFAULT '',
    CONSTRAINT uk_doctor_starts_at UNIQUE (doctor_id, starts_at)
);

CREATE TABLE IF NOT EXISTS notification_log (
    id BIGSERIAL PRIMARY KEY,
    clinic_id BIGINT NOT NULL,
    appointment_id BIGINT,
    channel VARCHAR(30) NOT NULL,
    recipient_phone VARCHAR(60) NOT NULL,
    message TEXT NOT NULL,
    sent_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE appointment ENABLE ROW LEVEL SECURITY;
ALTER TABLE appointment FORCE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS clinic_isolation_policy ON appointment;
CREATE POLICY clinic_isolation_policy ON appointment
    USING (clinic_id = NULLIF(current_setting('app.tenant_id', true), '')::bigint)
    WITH CHECK (clinic_id = NULLIF(current_setting('app.tenant_id', true), '')::bigint);

ALTER TABLE notification_log ENABLE ROW LEVEL SECURITY;
ALTER TABLE notification_log FORCE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS notif_isolation_policy ON notification_log;
CREATE POLICY notif_isolation_policy ON notification_log
    USING (clinic_id = NULLIF(current_setting('app.tenant_id', true), '')::bigint)
    WITH CHECK (clinic_id = NULLIF(current_setting('app.tenant_id', true), '')::bigint);

GRANT USAGE ON SCHEMA public TO sahels_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE appointment TO sahels_app;
GRANT USAGE, SELECT ON SEQUENCE appointment_id_seq TO sahels_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE notification_log TO sahels_app;
GRANT USAGE, SELECT ON SEQUENCE notification_log_id_seq TO sahels_app;
