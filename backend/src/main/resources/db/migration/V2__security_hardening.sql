-- =============================================================================
-- Gately - V2 Security Hardening
-- 1. Server-side JWT revocation via per-user monotonic token_version counter.
-- 2. Partial unique index preventing duplicate CONFIRMED registrations in the
--    same batch even if application-level checks are bypassed.
-- =============================================================================

ALTER TABLE users
    ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE users
    ADD CONSTRAINT chk_users_token_version_non_neg CHECK (token_version >= 0);

CREATE UNIQUE INDEX uq_registrations_batch_participant_confirmed
    ON registrations (batch_id, participant_id)
    WHERE status = 'CONFIRMED';
