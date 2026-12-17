-- ----------------------------------------------------------------------------
-- #142 Step 2: tailor-made trips - proposal editor and customer online accept
--
-- Builds on Step 1 (script/sql/boxhilltravel_tailor_made.sql), which must already be applied.
-- MySQL 8. The two table-creation blocks and the new column on holidays_order are written to run
-- once; re-running this whole script a second time will error on those (same as every other
-- CREATE TABLE / ADD COLUMN script in this repo) - the dict/menu/permission inserts below them
-- are idempotent and safe to re-run.
-- ----------------------------------------------------------------------------

-- ----------------------------------------------------------------------------
-- holidays_order: the accepted-proposal-version link Step 1 left for Step 2 to use.
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_order`
    ADD COLUMN `proposal_version_id` bigint(20) NULL COMMENT 'accepted proposal version this order was created from (#142 Step 2)' AFTER `enquiry_id`;

-- ----------------------------------------------------------------------------
-- Proposal tables
-- ----------------------------------------------------------------------------

CREATE TABLE `holidays_tm_proposal` (
    `id`                  bigint(20)     NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `proposal_no`         varchar(30)    NOT NULL COMMENT 'e.g. TM2612090001',
    `enquiry_id`          bigint(20)     NOT NULL COMMENT 'holidays_customer_contact_us.id',
    `customer_user_id`    bigint(20)     NULL COMMENT 'sys_user.user_id once linked',
    `title`               varchar(200)   NOT NULL,
    `status`              varchar(20)    NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT | SENT | CHANGES_REQUESTED | ACCEPTED | EXPIRED | WITHDRAWN',
    `current_version_id`  bigint(20)     NULL COMMENT 'latest SENT version',
    `accepted_version_id` bigint(20)     NULL,
    `order_id`            bigint(20)     NULL,
    `create_dept`         bigint(20)     NULL,
    `create_by`           bigint(20)     NULL,
    `create_time`         datetime       NULL,
    `update_by`           bigint(20)     NULL,
    `update_time`         datetime       NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_proposal_no` (`proposal_no`),
    KEY `idx_tm_proposal_enquiry` (`enquiry_id`),
    KEY `idx_tm_proposal_customer` (`customer_user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'Tailor-made proposal header (#142 Step 2)';

CREATE TABLE `holidays_tm_proposal_version` (
    `id`                    bigint(20)     NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `proposal_id`           bigint(20)     NOT NULL,
    `version_no`            int(11)        NOT NULL,
    `status`                varchar(20)    NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT | SENT | SUPERSEDED | CHANGES_REQUESTED | ACCEPTED | EXPIRED',
    `based_on_tour_id`      bigint(20)     NULL,
    `start_date`            date           NULL,
    `end_date`              date           NULL,
    `nights`                int(11)        NULL,
    `adults`                int(11)        NOT NULL DEFAULT 1,
    `children`              int(11)        NOT NULL DEFAULT 0,
    `hotel_level`           varchar(20)    NULL COMMENT 'STANDARD_3 | SUPERIOR_4 | DELUXE_5 | MIXED (dict holidays_hotel_level)',
    `hotel_notes`           varchar(500)   NULL,
    `room_arrangement`      varchar(200)   NULL,
    `intro_text`            text           NULL,
    `inclusions`            json           NULL,
    `exclusions`            json           NULL,
    `currency`              varchar(10)    NOT NULL DEFAULT 'USD',
    `total_price`           decimal(18, 2) NOT NULL DEFAULT 0.00,
    `price_per_person`      decimal(18, 2) NULL COMMENT 'display only, computed server-side',
    `non_refundable_amount` decimal(18, 2) NOT NULL DEFAULT 0.00,
    `non_refundable_items`  json           NULL COMMENT '[{"label":"…","amount":420.00}]',
    `deposit_per_person`    decimal(18, 2) NULL COMMENT 'snapshot of config at send time',
    `cancellation_policy_code` varchar(30) NOT NULL DEFAULT 'TAILOR_MADE',
    `valid_days`            int(11)        NOT NULL DEFAULT 14,
    `sent_time`             datetime       NULL,
    `valid_until`           datetime       NULL,
    `customer_message`      text           NULL,
    `internal_note`         text           NULL COMMENT 'never returned by the public API',
    `change_request`        text           NULL,
    `change_request_time`   datetime       NULL,
    `accepted_time`         datetime       NULL,
    `accepted_by_user_id`   bigint(20)     NULL,
    `accepted_ip`           varchar(64)    NULL,
    `terms_version`         varchar(30)    NULL,
    `view_count`            int(11)        NOT NULL DEFAULT 0,
    `first_viewed_time`     datetime       NULL,
    `reminder_sent_time`    datetime       NULL,
    `create_by`             bigint(20)     NULL,
    `create_time`           datetime       NULL,
    `update_by`             bigint(20)     NULL,
    `update_time`           datetime       NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_proposal_version` (`proposal_id`, `version_no`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'Tailor-made proposal version, immutable once SENT (#142 Step 2)';

CREATE TABLE `holidays_tm_proposal_day` (
    `id`                  bigint(20)   NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `version_id`          bigint(20)   NOT NULL,
    `day_number`          int(11)      NOT NULL,
    `day_date`            date         NULL,
    `title`               varchar(200) NOT NULL,
    `description`         text         NULL,
    `from_destination_id` bigint(20)   NULL,
    `to_destination_id`   bigint(20)   NULL,
    `meals`               varchar(50)  NULL,
    `hotel_name`          varchar(200) NULL,
    `hotel_level`         varchar(20)  NULL COMMENT 'override for this night only',
    `activities`          json         NULL COMMENT '[{"title":"…","subtitle":"…","description":"…","icon":"…"}]',
    `image_url`           varchar(500) NULL,
    `sort_order`          int(11)      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_tm_proposal_day_version` (`version_id`, `day_number`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'One day of a proposal version itinerary (#142 Step 2)';

-- ----------------------------------------------------------------------------
-- Dicts
-- ----------------------------------------------------------------------------

INSERT INTO sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762600000000000010, 'Hotel level', 'holidays_hotel_level', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, '#142 Step 2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'holidays_hotel_level');

INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000031, 1, '3-star / Standard', 'STANDARD_3', 'holidays_hotel_level', NULL, NULL, 'Y', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_hotel_level' AND dict_value = 'STANDARD_3');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000032, 2, '4-star / Superior', 'SUPERIOR_4', 'holidays_hotel_level', NULL, 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_hotel_level' AND dict_value = 'SUPERIOR_4');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000033, 3, '5-star / Deluxe', 'DELUXE_5', 'holidays_hotel_level', NULL, 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_hotel_level' AND dict_value = 'DELUXE_5');
INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762700000000000034, 4, 'Mixed', 'MIXED', 'holidays_hotel_level', NULL, 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'holidays_hotel_level' AND dict_value = 'MIXED');

-- holidays_order_type was already created by Step 1 (boxhilltravel_tailor_made.sql) - not repeated here.

-- ----------------------------------------------------------------------------
-- Menu: hidden "Proposal editor" route plus the order pay-link permission's sibling for proposals.
-- Hidden (visible='1') because the plus-ui proposal-editor screen is a follow-up PR; the API
-- exists now so the button permissions can be granted ahead of it.
-- ----------------------------------------------------------------------------

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000010, 'Proposal editor', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:list'), 6, 'proposal', 'boxhilltravel_manager/enquiry/proposal', '', 'N', 'Y', 'C', '1', '0', 'boxhilltravel_manager:tm_proposal:query', 'edit', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Tailor-made proposal editor (#142 Step 2) - hidden until the plus-ui screen ships'
FROM DUAL WHERE EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:enquiry:list')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tm_proposal:query' AND menu_type = 'C');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000011, 'Proposal add', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:tm_proposal:query' AND menu_type = 'C'), 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tm_proposal:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tm_proposal:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000012, 'Proposal edit', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:tm_proposal:query' AND menu_type = 'C'), 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tm_proposal:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tm_proposal:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000013, 'Proposal send', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:tm_proposal:query' AND menu_type = 'C'), 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tm_proposal:send', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tm_proposal:send');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1762500000000000014, 'Proposal convert to order', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:tm_proposal:query' AND menu_type = 'C'), 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tm_proposal:convert', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tm_proposal:convert');

-- ----------------------------------------------------------------------------
-- Grant the new proposal permissions to every role that already holds the Step 1 enquiry
-- permission, same pattern as Step 1 used for its own menu rows.
-- ----------------------------------------------------------------------------

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT rm.role_id, m.menu_id
FROM sys_role_menu rm
JOIN sys_menu existing ON existing.menu_id = rm.menu_id AND existing.perms = 'boxhilltravel_manager:enquiry:list'
JOIN sys_menu m ON m.perms IN (
    'boxhilltravel_manager:tm_proposal:query', 'boxhilltravel_manager:tm_proposal:add', 'boxhilltravel_manager:tm_proposal:edit',
    'boxhilltravel_manager:tm_proposal:send', 'boxhilltravel_manager:tm_proposal:convert'
)
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu existing2 WHERE existing2.role_id = rm.role_id AND existing2.menu_id = m.menu_id);
