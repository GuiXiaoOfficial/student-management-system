-- Apply once to an existing phase-two sms_db. Fresh installs use schema.sql.
USE sms_db;

ALTER TABLE sys_user
    ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ADD CONSTRAINT chk_user_enabled CHECK (enabled IN (0, 1));
