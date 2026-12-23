-- ----------------------------------------------------------------------------
-- #240: public "view without login" proposal link.
--
-- Builds on script/sql/boxhilltravel_tailor_made_step2.sql, which must already be applied.
-- MySQL 8. Written to run once, same as every other ADD COLUMN script in this repo.
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_tm_proposal`
    ADD COLUMN `access_token` varchar(43) NULL COMMENT 'random token for the public view-without-login link (#240)' AFTER `proposal_no`;

-- Backfill existing proposals so every row has a usable link, not just ones created from now on.
UPDATE `holidays_tm_proposal` SET `access_token` = REPLACE(UUID(), '-', '') WHERE `access_token` IS NULL;

ALTER TABLE `holidays_tm_proposal`
    MODIFY COLUMN `access_token` varchar(43) NOT NULL,
    ADD UNIQUE KEY `uk_tm_proposal_access_token` (`access_token`);
