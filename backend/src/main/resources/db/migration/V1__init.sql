-- =============================================================================
-- Gately - V1 Initial Schema
-- Note: ENUM columns use VARCHAR + CHECK constraints for strict DB-level domain
-- enforcement with full Hibernate 6 ddl-auto=validate & Flyway compatibility.
-- =============================================================================

CREATE TABLE users (
    id            UUID         PRIMARY KEY,
    name          VARCHAR(150) NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_users_role CHECK (role IN ('PARTICIPANT', 'ORGANIZER', 'STAFF'))
);

CREATE UNIQUE INDEX idx_users_email ON users (email);
ALTER TABLE users ADD CONSTRAINT uq_users_email UNIQUE USING INDEX idx_users_email;

CREATE TABLE events (
    id           UUID         PRIMARY KEY,
    organizer_id UUID         NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    title        VARCHAR(200) NOT NULL,
    description  TEXT,
    location     VARCHAR(255) NOT NULL,
    starts_at    TIMESTAMPTZ  NOT NULL,
    ends_at      TIMESTAMPTZ  NOT NULL,
    banner_url   VARCHAR(500),
    status       VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_events_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'CANCELLED')),
    CONSTRAINT chk_events_dates  CHECK (ends_at > starts_at)
);

CREATE INDEX idx_events_organizer_id ON events (organizer_id);
CREATE INDEX idx_events_status_starts_at ON events (status, starts_at);

CREATE TABLE batches (
    id          UUID         PRIMARY KEY,
    event_id    UUID         NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    name        VARCHAR(120) NOT NULL,
    capacity    INTEGER      NOT NULL,
    price_cents BIGINT       NOT NULL DEFAULT 0,
    sold_count  INTEGER      NOT NULL DEFAULT 0,
    starts_at   TIMESTAMPTZ  NOT NULL,
    ends_at     TIMESTAMPTZ  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_batches_capacity_positive CHECK (capacity > 0),
    CONSTRAINT chk_batches_price_non_neg     CHECK (price_cents >= 0),
    CONSTRAINT chk_batches_sold_non_neg      CHECK (sold_count >= 0),
    CONSTRAINT chk_batches_no_overbooking    CHECK (sold_count <= capacity),
    CONSTRAINT chk_batches_dates             CHECK (ends_at > starts_at)
);

CREATE INDEX idx_batches_event_id ON batches (event_id);

CREATE TABLE registrations (
    id             UUID         PRIMARY KEY,
    batch_id       UUID         NOT NULL REFERENCES batches (id) ON DELETE RESTRICT,
    participant_id UUID         NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    status         VARCHAR(20)  NOT NULL DEFAULT 'CONFIRMED',
    qr_token       VARCHAR(128) NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_registrations_status CHECK (status IN ('CONFIRMED', 'CANCELLED'))
);

CREATE UNIQUE INDEX idx_registrations_qr_token ON registrations (qr_token);
ALTER TABLE registrations ADD CONSTRAINT uq_registrations_qr_token UNIQUE USING INDEX idx_registrations_qr_token;
CREATE INDEX idx_registrations_batch_participant ON registrations (batch_id, participant_id);
CREATE INDEX idx_registrations_participant_id ON registrations (participant_id);

CREATE TABLE check_ins (
    id              UUID        PRIMARY KEY,
    registration_id UUID        NOT NULL REFERENCES registrations (id) ON DELETE RESTRICT,
    checked_in_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    checked_in_by   UUID        NOT NULL REFERENCES users (id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX idx_check_ins_registration_id ON check_ins (registration_id);
ALTER TABLE check_ins ADD CONSTRAINT uq_check_ins_registration_id UNIQUE USING INDEX idx_check_ins_registration_id;

CREATE TABLE event_staff (
    event_id UUID NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    user_id  UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    PRIMARY KEY (event_id, user_id)
);

CREATE INDEX idx_event_staff_user_id ON event_staff (user_id);