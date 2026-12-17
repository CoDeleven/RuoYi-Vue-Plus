-- ----------------------------------------------------------------------------
-- Deposit / balance payments (#136): a customer can pay a per-traveller deposit
-- now and the balance later (balance due 60 days before departure by default),
-- instead of always paying in full. Existing orders are unaffected - they stay
-- on the FULL plan with no deposit/balance amounts.
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_order`
    ADD COLUMN `payment_plan` VARCHAR(20) NOT NULL DEFAULT 'FULL' COMMENT 'FULL | DEPOSIT' AFTER `traveler_reminder_7_sent_at`,
    ADD COLUMN `deposit_amount` DECIMAL(12, 2) NULL COMMENT 'Amount charged up front on a DEPOSIT-plan order' AFTER `payment_plan`,
    ADD COLUMN `balance_amount` DECIMAL(12, 2) NULL COMMENT 'total_amount - deposit_amount on a DEPOSIT-plan order' AFTER `deposit_amount`,
    ADD COLUMN `balance_due_date` DATE NULL AFTER `balance_amount`,
    ADD COLUMN `balance_reminder_14_sent_at` DATETIME NULL AFTER `balance_due_date`,
    ADD COLUMN `balance_reminder_3_sent_at` DATETIME NULL AFTER `balance_reminder_14_sent_at`,
    ADD COLUMN `balance_reminder_due_sent_at` DATETIME NULL AFTER `balance_reminder_3_sent_at`,
    ADD COLUMN `balance_overdue_notified_at` DATETIME NULL COMMENT 'Set once the balance is found unpaid past its due date; the order is never auto-cancelled' AFTER `balance_reminder_due_sent_at`;

-- One order can now have two payment rows over time (deposit, then balance); every existing row
-- is a single, already-complete payment, so it backfills to FULL.
ALTER TABLE `holidays_order_payment`
    ADD COLUMN `payment_type` VARCHAR(20) NOT NULL DEFAULT 'FULL' COMMENT 'FULL | DEPOSIT | BALANCE' AFTER `payment_method`;

-- NULL (the default for all existing tours) means "use the configured global default deposit".
ALTER TABLE `holidays_tour`
    ADD COLUMN `deposit_per_person` DECIMAL(12, 2) NULL COMMENT 'Deposit per traveller for this tour; null = global default' AFTER `cancellation_policy_code`;
