-- ----------------------------------------------------------------------------
-- BoxHillTravel admin: per-area button permissions (sys_menu, menu_type = 'F')
-- 后台按钮权限补全：每个管理页面下的 查询/新增/修改/删除 等按钮
--
-- WHY
--   Every admin API already checks its own permission string (@SaCheckPermission) and
--   plus-ui already hides buttons by the same strings, but most BoxHillTravel pages were
--   created by hand in System > Menu without their button rows. Without those rows the
--   System > Role tree only shows whole pages, so a role cannot be given e.g. "edit but
--   not delete". This script adds the missing button rows under each page.
--
-- HOW TO RUN
--   1. Back up sys_menu first:  CREATE TABLE sys_menu_bak_20261218 AS SELECT * FROM sys_menu;
--   2. Run the CHECK query below. Every page should return exactly one row. A page that
--      returns nothing gets no buttons (its INSERTs are skipped, not failed) - fix that page's
--      "Permission" field in System > Menu to the string shown, then re-run this script.
--      (Itinerary, activity, service item and departure buttons fall back to the Tours page,
--      and page-content / tag buttons fall back to the Destinations page, when those pages
--      don't have their own menu row.)
--   3. Run the whole file (MySQL). Then run the query at the bottom: it lists any button that
--      still is not in place.
--   4. In System > Role, edit each role and tick the buttons it should have. Nothing is
--      granted automatically: existing roles keep exactly the rights they have today, and the
--      super admin role ignores this table anyway. Users must log out and in again to pick up
--      role changes.
--
-- SAFE TO RE-RUN
--   Every INSERT is "INSERT ... SELECT ... WHERE NOT EXISTS": a row whose permission string
--   already exists anywhere in sys_menu is skipped, so running it twice (or after the older
--   home_banner / orders_overhaul / admin_permission_seed / contact_us_reply scripts) changes
--   nothing. Parent pages are looked up by their perms string, never by a hard-coded id.
--   New rows use menu_id 1761400000011000001+; rows the older scripts already define keep
--   the same ids. If a menu_id is somehow taken, that row is skipped and shows up in the
--   check at the bottom.
--
-- NOT INCLUDED
--   featured_destination:* (the plus-ui page has no backend API on this branch) and
--   dashboard:summary (already seeded by boxhilltravel_dashboard.sql).
--
-- CHECK FIRST: page rows this script hangs buttons under (expect one row per page)
--   SELECT menu_id, menu_name, menu_type, perms FROM sys_menu
--   WHERE perms IN (
--     'boxhilltravel_manager:tour:list', 'boxhilltravel_manager:tour_itinerary:list',
--     'boxhilltravel_manager:tour_itinerary_activity:list', 'boxhilltravel_manager:tour_service_item:list',
--     'boxhilltravel_manager:departure:list', 'boxhilltravel_manager:featured_tour:list',
--     'boxhilltravel-manager:hot_deal_tour:list', 'boxhilltravel_manager:destination:list',
--     'boxhilltravel_manager:destination_page_content:list', 'boxhilltravel_manager:destination_tag:list',
--     'boxhilltravel_manager:faq_group:list', 'boxhilltravel_manager:faq_item:list',
--     'boxhilltravel_manager:home_banner:list', 'boxhilltravel_manager:order:list',
--     'boxhilltravel_manager:contact_us:list', 'boxhilltravel_manager:review:list',
--     'boxhilltravel_manager:customer_user:list')
--   ORDER BY perms;
--   (Note the hot deal page uses a hyphen: 'boxhilltravel-manager:...'. That is intentional,
--   it is what the backend checks.)
-- ----------------------------------------------------------------------------

-- ----------------------------------------------------------------------------
-- Tours 旅游线路  (page perms = 'boxhilltravel_manager:tour:list')
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000001, 'Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000001);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000002, 'Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Also covers Excel import.'
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000002);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000003, 'Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Also covers publish/unpublish, sort order, search rebuild, image migration.'
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000003);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000004, 'Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000004);

-- ----------------------------------------------------------------------------
-- Tour itinerary days 行程  (page perms = 'boxhilltravel_manager:tour_itinerary:list', falls back to the 'boxhilltravel_manager:tour:list' page)
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000005, 'Itinerary 行程: Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_itinerary:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000005);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000006, 'Itinerary 行程: Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_itinerary:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000006);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000007, 'Itinerary 行程: Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_itinerary:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000007);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000008, 'Itinerary 行程: Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_itinerary:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000008);

-- ----------------------------------------------------------------------------
-- Itinerary activities 行程活动  (page perms = 'boxhilltravel_manager:tour_itinerary_activity:list', falls back to the 'boxhilltravel_manager:tour:list' page)
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000009, 'Activity 活动: Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_itinerary_activity:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary_activity:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary_activity:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000009);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000010, 'Activity 活动: Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_itinerary_activity:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary_activity:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary_activity:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000010);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000011, 'Activity 活动: Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_itinerary_activity:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary_activity:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary_activity:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000011);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000012, 'Activity 活动: Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_itinerary_activity:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary_activity:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_itinerary_activity:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000012);

-- ----------------------------------------------------------------------------
-- Tour service items 服务项目  (page perms = 'boxhilltravel_manager:tour_service_item:list', falls back to the 'boxhilltravel_manager:tour:list' page)
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000013, 'Service item 服务项目: Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_service_item:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_service_item:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_service_item:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000013);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000014, 'Service item 服务项目: Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_service_item:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_service_item:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_service_item:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000014);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000015, 'Service item 服务项目: Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_service_item:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_service_item:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_service_item:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000015);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000016, 'Service item 服务项目: Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:tour_service_item:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_service_item:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour_service_item:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000016);

-- ----------------------------------------------------------------------------
-- Departures 出发团期  (page perms = 'boxhilltravel_manager:departure:list', falls back to the 'boxhilltravel_manager:tour:list' page)
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000017, 'Departure 团期: Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:departure:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:departure:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:departure:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000017);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000018, 'Departure 团期: Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:departure:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:departure:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:departure:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000018);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000019, 'Departure 团期: Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:departure:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:departure:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:departure:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000019);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000020, 'Departure 团期: Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:departure:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:departure:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:tour:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:departure:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000020);

-- ----------------------------------------------------------------------------
-- Featured tours 精选线路  (page perms = 'boxhilltravel_manager:featured_tour:list')
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000021, 'Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:featured_tour:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:featured_tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:featured_tour:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000021);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000022, 'Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:featured_tour:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:featured_tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:featured_tour:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000022);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000023, 'Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:featured_tour:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:featured_tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:featured_tour:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000023);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000024, 'Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:featured_tour:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:featured_tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:featured_tour:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000024);

-- ----------------------------------------------------------------------------
-- Hot deal tours 特惠线路 (hyphen prefix)  (page perms = 'boxhilltravel-manager:hot_deal_tour:list')
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000025, 'Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel-manager:hot_deal_tour:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel-manager:hot_deal_tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel-manager:hot_deal_tour:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000025);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000026, 'Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel-manager:hot_deal_tour:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel-manager:hot_deal_tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel-manager:hot_deal_tour:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000026);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000027, 'Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel-manager:hot_deal_tour:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel-manager:hot_deal_tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel-manager:hot_deal_tour:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000027);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000028, 'Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel-manager:hot_deal_tour:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel-manager:hot_deal_tour:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel-manager:hot_deal_tour:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000028);

-- ----------------------------------------------------------------------------
-- Destinations 目的地  (page perms = 'boxhilltravel_manager:destination:list')
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000029, 'Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000029);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000030, 'Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000030);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000031, 'Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000031);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000032, 'Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000032);

-- ----------------------------------------------------------------------------
-- Destination page content 目的地页面内容  (page perms = 'boxhilltravel_manager:destination_page_content:list', falls back to the 'boxhilltravel_manager:destination:list' page)
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000033, 'Page content 页面内容: Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination_page_content:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_page_content:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_page_content:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000033);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000034, 'Page content 页面内容: Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination_page_content:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_page_content:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_page_content:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000034);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000035, 'Page content 页面内容: Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination_page_content:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_page_content:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_page_content:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000035);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000036, 'Page content 页面内容: Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination_page_content:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_page_content:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_page_content:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000036);

-- ----------------------------------------------------------------------------
-- Destination tags 目的地标签  (page perms = 'boxhilltravel_manager:destination_tag:list', falls back to the 'boxhilltravel_manager:destination:list' page)
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000037, 'Tag 标签: Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination_tag:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_tag:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_tag:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000037);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000038, 'Tag 标签: Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination_tag:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_tag:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_tag:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000038);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000039, 'Tag 标签: Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination_tag:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_tag:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_tag:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000039);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000040, 'Tag 标签: Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:destination_tag:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT COALESCE((SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_tag:list'), (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination:list')) AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:destination_tag:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000040);

-- ----------------------------------------------------------------------------
-- FAQ groups 常见问题分组  (page perms = 'boxhilltravel_manager:faq_group:list')
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000041, 'Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:faq_group:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_group:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_group:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000041);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000042, 'Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:faq_group:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_group:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_group:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000042);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000043, 'Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:faq_group:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_group:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_group:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000043);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000044, 'Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:faq_group:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_group:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_group:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000044);

-- ----------------------------------------------------------------------------
-- FAQ items 常见问题  (page perms = 'boxhilltravel_manager:faq_item:list')
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000045, 'Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:faq_item:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_item:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_item:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000045);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000046, 'Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:faq_item:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_item:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_item:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000046);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000047, 'Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:faq_item:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_item:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_item:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000047);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000048, 'Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:faq_item:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_item:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:faq_item:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000048);

-- ----------------------------------------------------------------------------
-- Home banner 首页横幅 (already seeded by boxhilltravel_home_banner.sql; same ids)  (page perms = 'boxhilltravel_manager:home_banner:list')
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000001000011, 'Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:home_banner:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:home_banner:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:home_banner:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000001000011);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000001000012, 'Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:home_banner:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:home_banner:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:home_banner:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000001000012);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000001000013, 'Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:home_banner:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:home_banner:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:home_banner:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000001000013);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000001000014, 'Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:home_banner:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:home_banner:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:home_banner:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000001000014);

-- ----------------------------------------------------------------------------
-- Orders 订单  (page perms = 'boxhilltravel_manager:order:list')
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000049, 'Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000049);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000050, 'Edit 修改', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Travellers, dates, rooms, documents, staff remark, mark travelled.'
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000050);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000051, 'Refund 退款', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:refund', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Also covers removing a traveller and the cancellation quote.'
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:refund')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000051);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000002000001, 'Export 导出', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:export', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:export')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000002000001);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000003000001, 'Confirm 确认订单', p.page_id, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:confirm', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Also covers resending confirmation and balance-payment emails.'
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:confirm')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000003000001);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000003000002, 'Cancel 取消订单', p.page_id, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:cancel', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:cancel')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000003000002);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000003000003, 'View passport numbers 查看完整护照号', p.page_id, 7, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:pii', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Only grant to the owner or a chosen role - every reveal is logged.'
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:pii')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000003000003);

-- ----------------------------------------------------------------------------
-- Customer messages / Contact us 客户留言  (page perms = 'boxhilltravel_manager:contact_us:list')
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000052, 'Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:contact_us:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:contact_us:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:contact_us:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000052);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000053, 'Edit 修改', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:contact_us:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Read/handled status, assign, staff note.'
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:contact_us:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:contact_us:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000053);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000054, 'Delete 删除', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:contact_us:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:contact_us:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:contact_us:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000054);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000010000001, 'Reply 回复', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:contact_us:reply', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:contact_us:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:contact_us:reply')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000010000001);

-- ----------------------------------------------------------------------------
-- Reviews 评价  (page perms = 'boxhilltravel_manager:review:list')
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000055, 'Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:review:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:review:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:review:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000055);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000056, 'Add 新增', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:review:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:review:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:review:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000056);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000057, 'Edit 修改', p.page_id, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:review:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Also covers the featured toggle.'
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:review:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:review:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000057);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000058, 'Delete 删除', p.page_id, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:review:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:review:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:review:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000058);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000059, 'Audit 审核', p.page_id, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:review:audit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Approve / reject reviews.'
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:review:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:review:audit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000059);

-- ----------------------------------------------------------------------------
-- Customer accounts 客户账号  (page perms = 'boxhilltravel_manager:customer_user:list')
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000060, 'Query 查询', p.page_id, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:customer_user:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:customer_user:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:customer_user:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000060);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000011000061, 'Status 启用停用', p.page_id, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:customer_user:status', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM (SELECT (SELECT MIN(menu_id) FROM sys_menu WHERE perms = 'boxhilltravel_manager:customer_user:list') AS page_id) p
WHERE p.page_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:customer_user:status')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1761400000011000061);

-- ----------------------------------------------------------------------------
-- Step 3 (after running): any permission listed here was NOT created, usually because
-- its page row was not found by its perms string. Fix that page's Permission field in
-- System > Menu and re-run this script. An empty result means everything is in place.
-- ----------------------------------------------------------------------------
SELECT t.perms AS missing_button_permission
FROM (
    SELECT 'boxhilltravel_manager:tour:query' AS perms
    UNION ALL SELECT 'boxhilltravel_manager:tour:add'
    UNION ALL SELECT 'boxhilltravel_manager:tour:edit'
    UNION ALL SELECT 'boxhilltravel_manager:tour:remove'
    UNION ALL SELECT 'boxhilltravel_manager:tour_itinerary:query'
    UNION ALL SELECT 'boxhilltravel_manager:tour_itinerary:add'
    UNION ALL SELECT 'boxhilltravel_manager:tour_itinerary:edit'
    UNION ALL SELECT 'boxhilltravel_manager:tour_itinerary:remove'
    UNION ALL SELECT 'boxhilltravel_manager:tour_itinerary_activity:query'
    UNION ALL SELECT 'boxhilltravel_manager:tour_itinerary_activity:add'
    UNION ALL SELECT 'boxhilltravel_manager:tour_itinerary_activity:edit'
    UNION ALL SELECT 'boxhilltravel_manager:tour_itinerary_activity:remove'
    UNION ALL SELECT 'boxhilltravel_manager:tour_service_item:query'
    UNION ALL SELECT 'boxhilltravel_manager:tour_service_item:add'
    UNION ALL SELECT 'boxhilltravel_manager:tour_service_item:edit'
    UNION ALL SELECT 'boxhilltravel_manager:tour_service_item:remove'
    UNION ALL SELECT 'boxhilltravel_manager:departure:query'
    UNION ALL SELECT 'boxhilltravel_manager:departure:add'
    UNION ALL SELECT 'boxhilltravel_manager:departure:edit'
    UNION ALL SELECT 'boxhilltravel_manager:departure:remove'
    UNION ALL SELECT 'boxhilltravel_manager:featured_tour:query'
    UNION ALL SELECT 'boxhilltravel_manager:featured_tour:add'
    UNION ALL SELECT 'boxhilltravel_manager:featured_tour:edit'
    UNION ALL SELECT 'boxhilltravel_manager:featured_tour:remove'
    UNION ALL SELECT 'boxhilltravel-manager:hot_deal_tour:query'
    UNION ALL SELECT 'boxhilltravel-manager:hot_deal_tour:add'
    UNION ALL SELECT 'boxhilltravel-manager:hot_deal_tour:edit'
    UNION ALL SELECT 'boxhilltravel-manager:hot_deal_tour:remove'
    UNION ALL SELECT 'boxhilltravel_manager:destination:query'
    UNION ALL SELECT 'boxhilltravel_manager:destination:add'
    UNION ALL SELECT 'boxhilltravel_manager:destination:edit'
    UNION ALL SELECT 'boxhilltravel_manager:destination:remove'
    UNION ALL SELECT 'boxhilltravel_manager:destination_page_content:query'
    UNION ALL SELECT 'boxhilltravel_manager:destination_page_content:add'
    UNION ALL SELECT 'boxhilltravel_manager:destination_page_content:edit'
    UNION ALL SELECT 'boxhilltravel_manager:destination_page_content:remove'
    UNION ALL SELECT 'boxhilltravel_manager:destination_tag:query'
    UNION ALL SELECT 'boxhilltravel_manager:destination_tag:add'
    UNION ALL SELECT 'boxhilltravel_manager:destination_tag:edit'
    UNION ALL SELECT 'boxhilltravel_manager:destination_tag:remove'
    UNION ALL SELECT 'boxhilltravel_manager:faq_group:query'
    UNION ALL SELECT 'boxhilltravel_manager:faq_group:add'
    UNION ALL SELECT 'boxhilltravel_manager:faq_group:edit'
    UNION ALL SELECT 'boxhilltravel_manager:faq_group:remove'
    UNION ALL SELECT 'boxhilltravel_manager:faq_item:query'
    UNION ALL SELECT 'boxhilltravel_manager:faq_item:add'
    UNION ALL SELECT 'boxhilltravel_manager:faq_item:edit'
    UNION ALL SELECT 'boxhilltravel_manager:faq_item:remove'
    UNION ALL SELECT 'boxhilltravel_manager:home_banner:query'
    UNION ALL SELECT 'boxhilltravel_manager:home_banner:add'
    UNION ALL SELECT 'boxhilltravel_manager:home_banner:edit'
    UNION ALL SELECT 'boxhilltravel_manager:home_banner:remove'
    UNION ALL SELECT 'boxhilltravel_manager:order:query'
    UNION ALL SELECT 'boxhilltravel_manager:order:edit'
    UNION ALL SELECT 'boxhilltravel_manager:order:refund'
    UNION ALL SELECT 'boxhilltravel_manager:order:export'
    UNION ALL SELECT 'boxhilltravel_manager:order:confirm'
    UNION ALL SELECT 'boxhilltravel_manager:order:cancel'
    UNION ALL SELECT 'boxhilltravel_manager:order:pii'
    UNION ALL SELECT 'boxhilltravel_manager:contact_us:query'
    UNION ALL SELECT 'boxhilltravel_manager:contact_us:edit'
    UNION ALL SELECT 'boxhilltravel_manager:contact_us:remove'
    UNION ALL SELECT 'boxhilltravel_manager:contact_us:reply'
    UNION ALL SELECT 'boxhilltravel_manager:review:query'
    UNION ALL SELECT 'boxhilltravel_manager:review:add'
    UNION ALL SELECT 'boxhilltravel_manager:review:edit'
    UNION ALL SELECT 'boxhilltravel_manager:review:remove'
    UNION ALL SELECT 'boxhilltravel_manager:review:audit'
    UNION ALL SELECT 'boxhilltravel_manager:customer_user:query'
    UNION ALL SELECT 'boxhilltravel_manager:customer_user:status'
) t
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = t.perms AND m.menu_type = 'F');
