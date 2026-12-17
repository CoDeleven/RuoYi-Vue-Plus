-- ----------------------------------------------------------------------------
-- Per-tour cancellation policy override (#33).
-- NULL (the default for all 139 existing tours) means "use the current standard
-- policy" - the same behaviour as before this column existed. Set it on a tour
-- only once the owner confirms that tour should use a different, already-coded
-- policy (see CancellationPolicy.java for the known codes).
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_tour`
    ADD COLUMN `cancellation_policy_code` VARCHAR(30) NULL COMMENT 'e.g. STD-2026-12-10; null = current standard policy' AFTER `single_supplement`;
