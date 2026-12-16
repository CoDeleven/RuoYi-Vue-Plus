-- ----------------------------------------------------------------------------
-- Contact-us enquiry workflow (#152 B11)
-- Lets staff track triage progress, assign an enquiry to a team member, leave an
-- internal note, and soft-delete a record instead of permanently losing it.
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_customer_contact_us`
    ADD COLUMN `handle_status` TINYINT NOT NULL DEFAULT 0 COMMENT '0 new, 1 in progress, 2 resolved' AFTER `read_time`,
    ADD COLUMN `assignee_id` BIGINT NULL COMMENT 'staff member handling this enquiry' AFTER `handle_status`,
    ADD COLUMN `staff_note` TEXT NULL COMMENT 'internal note, never shown or emailed to the customer' AFTER `assignee_id`,
    ADD COLUMN `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '0 active, 1 soft-deleted' AFTER `staff_note`;
