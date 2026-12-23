-- ----------------------------------------------------------------------------
-- #238 B1: stop new bookings on a departure without cancelling it.
-- MySQL 8. Written to run once, same as every other ADD COLUMN script in this repo.
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_departure`
    ADD COLUMN `sales_closed` tinyint(1) NOT NULL DEFAULT 0 COMMENT 'stops new bookings without changing status (#238 B1)' AFTER `status`;
