-- #158: cancellation-charge policy version stored on each order at checkout.
-- NULL on an existing order means "placed before policy versioning existed"; the refund
-- calculator treats that the same as the oldest known table (whichever table is lower wins).
ALTER TABLE `holidays_order`
    ADD COLUMN `policy_code` varchar(30) NULL COMMENT 'Cancellation policy code at checkout, e.g. STD-2026-12-10' AFTER `remark`;
