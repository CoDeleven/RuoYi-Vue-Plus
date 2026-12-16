-- ----------------------------------------------------------------------------
-- Stripe webhook retry cap (#152 B8)
-- Tracks how many times processing an inbox event has been attempted and failed,
-- so a permanently-broken event stops retrying after a fixed number of attempts
-- instead of being retried by the recovery scan forever.
-- ----------------------------------------------------------------------------

ALTER TABLE `stripe_webhook_event`
    ADD COLUMN `attempts` INT NOT NULL DEFAULT 0 AFTER `process_status`;
