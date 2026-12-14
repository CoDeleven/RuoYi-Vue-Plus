-- ----------------------------------------------------------------------------
-- 后台首页「经营概况」Business overview (#145)
-- 新增权限和索引，供 GET /boxhilltravel_manager/dashboard/summary 使用。
-- 只需执行一次。请先在生产库确认 menu_id 未被占用。
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_order`
    ADD KEY `idx_status_departure_date` (`status`, `departure_date`),
    ADD KEY `idx_status_create_time` (`status`, `create_time`),
    ADD KEY `idx_departure_id_status` (`departure_id`, `status`);

ALTER TABLE `holidays_order_payment`
    ADD KEY `idx_status_paid_time` (`status`, `paid_time`),
    ADD KEY `idx_order_id` (`order_id`);

ALTER TABLE `holidays_order_refund`
    ADD KEY `idx_status_create_time` (`status`, `create_time`),
    ADD KEY `idx_order_id` (`order_id`);

ALTER TABLE `holidays_order_traveler`
    ADD KEY `idx_order_id` (`order_id`);

ALTER TABLE `holidays_departure`
    ADD KEY `idx_departure_date_status` (`departure_date`, `status`);

ALTER TABLE `holidays_review`
    ADD KEY `idx_status` (`status`);

ALTER TABLE `holidays_customer_contact_us`
    ADD KEY `idx_read_status` (`read_status`);

-- ----------------------------------------------------------------------------
-- 按钮权限：首页经营概况（挂在已有的 order:list 菜单下，不新建页面）
-- ----------------------------------------------------------------------------

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000009000100, '首页经营概况', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list'), 90, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:dashboard:summary', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Admin home statistics'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:dashboard:summary');
