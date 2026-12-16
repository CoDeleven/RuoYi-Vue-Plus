-- ----------------------------------------------------------------------------
-- Admin orders overhaul (#134): confirm, staff cancel, traveller edit, history,
-- passport masking, staff notes.
-- ----------------------------------------------------------------------------

-- Order history: every status change and staff traveller edit (#134).
CREATE TABLE IF NOT EXISTS `holidays_order_event` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `order_id` BIGINT NOT NULL,
    `status_from` TINYINT NULL COMMENT 'null when the event is not a status change',
    `status_to` TINYINT NULL,
    `event_type` VARCHAR(30) NOT NULL COMMENT 'STATUS_CHANGE | TRAVELER_EDITED | NOTE',
    `note` VARCHAR(1000) NULL,
    `actor_user_id` BIGINT NULL COMMENT 'null for a system/scheduler/webhook-triggered event',
    `create_time` DATETIME NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_order_event_order` (`order_id`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Internal note for staff only; never shown or emailed to the customer (#134).
ALTER TABLE `holidays_order`
    ADD COLUMN `staff_remark` VARCHAR(2000) NULL COMMENT 'internal note, staff only' AFTER `remark`;

-- Button permissions. Idempotent: looks up the existing order-list menu's id rather than
-- hard-coding one, and only inserts a row that isn't already there.
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000003000001, '确认订单', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list'), 11, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:confirm', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL
WHERE EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:confirm');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000003000002, '取消订单', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list'), 12, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:cancel', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL
WHERE EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:cancel');

-- Full passport numbers: only a holder of this permission ever sees the unmasked value
-- (#134). Grant it only to the owner or a chosen role, not broadly like the others.
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000003000003, '查看完整护照号', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list'), 13, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:pii', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Only grant to the owner or a chosen role - every reveal is logged.'
FROM DUAL
WHERE EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:pii');

-- Grant confirm/cancel (not pii - see above) to every role that already has order:edit, so
-- existing order-management staff keep working without a separate manual grant step.
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:confirm')
FROM sys_role_menu rm
WHERE rm.menu_id = (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:edit')
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu existing
    WHERE existing.role_id = rm.role_id
      AND existing.menu_id = (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:confirm')
  );

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:cancel')
FROM sys_role_menu rm
WHERE rm.menu_id = (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:edit')
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu existing
    WHERE existing.role_id = rm.role_id
      AND existing.menu_id = (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:cancel')
  );
