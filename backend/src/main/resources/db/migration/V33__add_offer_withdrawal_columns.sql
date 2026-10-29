-- Migration V33: Add offer withdrawal columns to placement_offers (T47)

ALTER TABLE placement_offers
    ADD COLUMN withdrawn_at DATETIME(6) NULL AFTER response_notes,
    ADD COLUMN withdrawal_reason TEXT NULL AFTER withdrawn_at;

