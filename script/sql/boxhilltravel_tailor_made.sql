-- ----------------------------------------------------------------------------
-- #142 Step 1: tailor-made trips - enquiry pipeline, convert to order, pay link
--
-- Step 2 (proposal editor, customer accept) is a separate, later PR and is not part of this
-- script. MySQL 8, idempotent: safe to run more than once.
--
-- Schema this PR touches (there is no schema dump in the repo, #38):
--   holidays_customer_contact_us - extended with the enquiry pipeline columns below.
--     NOTE: assignee_id, staff_note and deleted already exist on this table from an earlier
--     change (#152 B11) - this script does NOT re-add them.
--   holidays_enquiry_note        - new: one row per status change, assignment, note, call, etc.
--   holidays_order               - extended with order_type, enquiry_id, non_refundable_amount.
--     NOTE: the cancellation-policy code column already exists as `policy_code` (#158); a
--     tailor-made order just stores the literal value 'TAILOR_MADE' there instead of a new
--     column, since a second policy-code column would duplicate it.
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_customer_contact_us`
    ADD COLUMN `enquiry_category` varchar(20)  NOT NULL DEFAULT 'GENERAL' COMMENT 'GENERAL | TAILOR_MADE' AFTER `deleted`,
    ADD COLUMN `pipeline_status`  varchar(20)  NOT NULL DEFAULT 'NEW' COMMENT 'tailor-made pipeline stage, see EnquiryPipelineStatus' AFTER `enquiry_category`,
    ADD COLUMN `customer_user_id` bigint(20)   NULL COMMENT 'linked website account (sys_user.user_id)' AFTER `pipeline_status`,
    ADD COLUMN `destination`      varchar(200) NULL COMMENT 'destination the customer wants' AFTER `customer_user_id`,
    ADD COLUMN `tour_id`          bigint(20)   NULL COMMENT 'tour the customer wants to customise' AFTER `destination`,
    ADD COLUMN `travel_when`      varchar(100) NULL COMMENT 'free text or month, e.g. Oct 2027' AFTER `tour_id`,
    ADD COLUMN `start_date`       date         NULL COMMENT 'requested trip start date' AFTER `travel_when`,
    ADD COLUMN `adults`           int(4)       NULL COMMENT 'adult traveller count' AFTER `start_date`,
    ADD COLUMN `children`         int(4)       NULL COMMENT 'child traveller count' AFTER `adults`,
    ADD COLUMN `budget_per_person` varchar(50) NULL COMMENT 'free-text budget per person' AFTER `children`,
    ADD COLUMN `reply_channel`    varchar(20)  NULL COMMENT 'EMAIL | WHATSAPP' AFTER `budget_per_person`,
    ADD COLUMN `lost_reason`      varchar(30)  NULL COMMENT 'see holidays_enquiry_lost_reason dict' AFTER `reply_channel`,
    ADD COLUMN `lost_note`        varchar(500) NULL COMMENT 'required when lost_reason = OTHER' AFTER `lost_reason`,
    ADD COLUMN `order_id`         bigint(20)   NULL COMMENT 'order created by converting this enquiry' AFTER `lost_note`,
    ADD COLUMN `last_contact_time` datetime    NULL COMMENT 'last time staff logged contact with the customer' AFTER `order_id`,
    ADD COLUMN `next_follow_up`   date         NULL COMMENT 'date staff should follow up by' AFTER `last_contact_time`,
    ADD COLUMN `source_page`      varchar(100) NULL COMMENT 'home | tailor-made | contact | tour page' AFTER `next_follow_up`;

ALTER TABLE `holidays_customer_contact_us`
    ADD KEY `idx_pipeline` (`enquiry_category`, `pipeline_status`),
    ADD KEY `idx_enquiry_customer` (`customer_user_id`),
    ADD KEY `idx_enquiry_order` (`order_id`);

-- Backfill: existing rows whose free-text enquiry_type is one of the tailor-made subjects become
-- TAILOR_MADE; everything else (including the "General"/contact-page subjects) stays GENERAL.
-- A read row is assumed already contacted; an unread one starts at NEW.
UPDATE `holidays_customer_contact_us`
   SET `enquiry_category` = 'TAILOR_MADE'
 WHERE `enquiry_type` IN ('Tailor-made quote', 'Package Customisation', 'Group Travel');

UPDATE `holidays_customer_contact_us`
   SET `pipeline_status` = IF(`read_status` = 1, 'CONTACTED', 'NEW');

-- ----------------------------------------------------------------------------
-- Enquiry activity log
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `holidays_enquiry_note` (
    `id`          bigint(20)   NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `enquiry_id`  bigint(20)   NOT NULL COMMENT 'holidays_customer_contact_us.id',
    `note_type`   varchar(20)  NOT NULL COMMENT 'NOTE | CALL | EMAIL | WHATSAPP | STATUS | SYSTEM',
    `content`     text         NOT NULL,
    `status_from` varchar(20)  NULL,
    `status_to`   varchar(20)  NULL,
    `create_by`   bigint(20)   NULL COMMENT 'staff user id; null for a system-generated row',
    `create_time` datetime     NULL,
    PRIMARY KEY (`id`),
    KEY `idx_enquiry_time` (`enquiry_id`, `create_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'Tailor-made enquiry activity log (#142)';

-- ----------------------------------------------------------------------------
-- Orders: order_type, link back to the enquiry, non-refundable amount
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_order`
    ADD COLUMN `order_type`             varchar(20)    NOT NULL DEFAULT 'STANDARD' COMMENT 'STANDARD | TAILOR_MADE',
    ADD COLUMN `enquiry_id`             bigint(20)     NULL COMMENT 'enquiry this order was converted from',
    ADD COLUMN `non_refundable_amount`  decimal(18, 2) NOT NULL DEFAULT 0.00 COMMENT 'supplier items paid in full with the deposit, never refunded';

ALTER TABLE `holidays_order`
    ADD KEY `idx_order_type` (`order_type`),
    ADD KEY `idx_order_enquiry` (`enquiry_id`);

-- ----------------------------------------------------------------------------
-- Dicts
-- ----------------------------------------------------------------------------

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762600000000000001, 'Enquiry status', 'holidays_enquiry_status', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Tailor-made enquiry pipeline status (#142)'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'holidays_enquiry_status');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000001, 1, 'New', 'NEW', 'holidays_enquiry_status', NULL, 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_status' AND dict_value = 'NEW');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000002, 2, 'Contacted', 'CONTACTED', 'holidays_enquiry_status', NULL, 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_status' AND dict_value = 'CONTACTED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000003, 3, 'Proposal sent', 'PROPOSAL_SENT', 'holidays_enquiry_status', NULL, 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_status' AND dict_value = 'PROPOSAL_SENT');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000004, 4, 'Accepted', 'ACCEPTED', 'holidays_enquiry_status', NULL, 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_status' AND dict_value = 'ACCEPTED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000005, 5, 'Won', 'WON', 'holidays_enquiry_status', NULL, 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_status' AND dict_value = 'WON');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000006, 6, 'On hold', 'ON_HOLD', 'holidays_enquiry_status', NULL, 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_status' AND dict_value = 'ON_HOLD');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000007, 7, 'Lost', 'LOST', 'holidays_enquiry_status', NULL, 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_status' AND dict_value = 'LOST');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762600000000000002, 'Enquiry lost reason', 'holidays_enquiry_lost_reason', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, '#142'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'holidays_enquiry_lost_reason');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000011, 1, 'Price', 'PRICE', 'holidays_enquiry_lost_reason', NULL, NULL, 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_lost_reason' AND dict_value = 'PRICE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000012, 2, 'Booked elsewhere', 'BOOKED_ELSEWHERE', 'holidays_enquiry_lost_reason', NULL, NULL, 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_lost_reason' AND dict_value = 'BOOKED_ELSEWHERE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000013, 3, 'Dates changed', 'DATES_CHANGED', 'holidays_enquiry_lost_reason', NULL, NULL, 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_lost_reason' AND dict_value = 'DATES_CHANGED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000014, 4, 'No response', 'NO_RESPONSE', 'holidays_enquiry_lost_reason', NULL, NULL, 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_lost_reason' AND dict_value = 'NO_RESPONSE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000015, 5, 'Trip cancelled', 'TRIP_CANCELLED', 'holidays_enquiry_lost_reason', NULL, NULL, 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_lost_reason' AND dict_value = 'TRIP_CANCELLED');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000016, 6, 'Not serviceable', 'NOT_SERVICEABLE', 'holidays_enquiry_lost_reason', NULL, NULL, 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_lost_reason' AND dict_value = 'NOT_SERVICEABLE');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000017, 7, 'Duplicate / spam', 'DUPLICATE_SPAM', 'holidays_enquiry_lost_reason', NULL, NULL, 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_lost_reason' AND dict_value = 'DUPLICATE_SPAM');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000018, 8, 'Other', 'OTHER', 'holidays_enquiry_lost_reason', NULL, NULL, 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_enquiry_lost_reason' AND dict_value = 'OTHER');

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762600000000000003, 'Order type', 'holidays_order_type', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, '#142'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'holidays_order_type');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000021, 1, 'Standard', 'STANDARD', 'holidays_order_type', NULL, NULL, 'Y', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_order_type' AND dict_value = 'STANDARD');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000022, 2, 'Tailor-made', 'TAILOR_MADE', 'holidays_order_type', NULL, 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_order_type' AND dict_value = 'TAILOR_MADE');

-- ----------------------------------------------------------------------------
-- Menu: Enquiries (new admin page, API only for now - plus-ui screens come after this PR)
-- The old Contact Us menu/permissions (boxhilltravel_manager:contact_us:*) are left exactly as
-- they are; both pages can read/write the same table until the admin is switched over.
-- ----------------------------------------------------------------------------

-- 2026-12-19 incident: on prod, no menu is actually named 'BoxHillTravel管理' (every top-level
-- feature menu, e.g. Home Banner, was added directly under the root instead), so the lookup below
-- silently matched nothing and this row got parent_id = NULL. A NULL parent_id (vs. the normal top
-- level value of 0) crashes /system/menu/getRouters for every admin user with a NullPointerException
-- ("element cannot be mapped to a null key"), since the menu tree is built by grouping on parent_id.
-- COALESCE(..., 0) makes this fall back to a top-level menu, matching what every other feature menu
-- on prod already does, instead of silently producing a bad NULL.
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000001, 'Enquiries', COALESCE((SELECT menu_id FROM sys_menu WHERE menu_name = 'BoxHillTravel管理'), 0), 2, 'enquiry', 'boxhilltravel_manager/enquiry/index', '', 'N', 'Y', 'C', '0', '0', 'boxhilltravel_manager:enquiry:list', 'message', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Tailor-made enquiry pipeline (#142)'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:list');

-- Prod already has a copy of this row with a broken NULL parent_id from the first time this script
-- ran, before this fix. Repair it in place (no-op if parent_id is already correct).
UPDATE sys_menu SET parent_id = 0 WHERE perms = 'boxhilltravel_manager:enquiry:list' AND parent_id IS NULL;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000002, 'Enquiry query', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:list'), 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:enquiry:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000003, 'Enquiry edit', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:list'), 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:enquiry:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000004, 'Enquiry assign', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:list'), 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:enquiry:assign', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:assign');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000005, 'Enquiry convert to order', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:list'), 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:enquiry:convert', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:convert');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000006, 'Enquiry remove', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:list'), 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:enquiry:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:remove');

-- Button permission: send a Stripe pay link from the order detail page (1.6)
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000007, 'Order payment link', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list'), 20, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:paylink', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:paylink');

-- ----------------------------------------------------------------------------
-- Grant the new permissions to every role that already holds boxhilltravel_manager:order:list
-- (i.e. every admin/manager role that can already see orders), so this isn't invisible to staff
-- who already manage bookings.
-- ----------------------------------------------------------------------------

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT rm.role_id, m.menu_id
FROM sys_role_menu rm
JOIN sys_menu existing ON existing.menu_id = rm.menu_id AND existing.perms = 'boxhilltravel_manager:order:list'
JOIN sys_menu m ON m.perms IN (
    'boxhilltravel_manager:enquiry:list', 'boxhilltravel_manager:enquiry:query', 'boxhilltravel_manager:enquiry:edit',
    'boxhilltravel_manager:enquiry:assign', 'boxhilltravel_manager:enquiry:convert', 'boxhilltravel_manager:enquiry:remove',
    'boxhilltravel_manager:order:paylink'
)
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu existing2 WHERE existing2.role_id = rm.role_id AND existing2.menu_id = m.menu_id);
