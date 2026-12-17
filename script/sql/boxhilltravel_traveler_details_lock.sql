-- ----------------------------------------------------------------------------
-- Traveller details lock (#79): customers confirm and lock their travellers'
-- details before a deadline (30 days before departure); after that only staff
-- can edit them.
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_order`
    ADD COLUMN `traveler_status` VARCHAR(20) NOT NULL DEFAULT 'INCOMPLETE' COMMENT 'INCOMPLETE | PENDING_CONFIRMATION | CONFIRMED' AFTER `staff_remark`,
    ADD COLUMN `traveler_confirmed_at` DATETIME NULL AFTER `traveler_status`,
    ADD COLUMN `traveler_confirmed_by` BIGINT NULL COMMENT 'customer_user_id when the customer confirmed; null for a staff or system lock' AFTER `traveler_confirmed_at`,
    ADD COLUMN `traveler_lock_deadline` DATE NULL COMMENT 'departure_date - 30 days' AFTER `traveler_confirmed_by`,
    ADD COLUMN `traveler_reminder_14_sent_at` DATETIME NULL AFTER `traveler_lock_deadline`,
    ADD COLUMN `traveler_reminder_7_sent_at` DATETIME NULL AFTER `traveler_reminder_14_sent_at`;

-- Backfill existing orders: a deadline so the scheduler can act on them, and a best-effort
-- status from whatever passport data they already have. Orders already cancelled/refunded/
-- completed are left as PENDING_CONFIRMATION (harmless - the scheduler and customer endpoint
-- both already ignore those statuses) rather than guessing CONFIRMED for trips that already
-- happened.
UPDATE `holidays_order`
SET `traveler_lock_deadline` = DATE_SUB(departure_date, INTERVAL 30 DAY)
WHERE departure_date IS NOT NULL;

UPDATE `holidays_order` o
SET o.traveler_status = 'PENDING_CONFIRMATION'
WHERE NOT EXISTS (
    SELECT 1 FROM holidays_order_traveler t
    WHERE t.order_id = o.id
      AND (t.passport_number IS NULL OR t.passport_number = '' OR t.passport_expiry_date IS NULL)
);
