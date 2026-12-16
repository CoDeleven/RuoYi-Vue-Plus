-- ----------------------------------------------------------------------------
-- 补充缺失的后台按钮权限（sys_menu，menu_type = 'F'）
--
-- 跟 boxhilltravel_home_banner.sql 一样是幂等写法：父级菜单通过已有同级按钮的 perms
-- 字符串去 SELECT 查找，不写死 menu_id；是否插入通过 WHERE NOT EXISTS 判断，可重复执行。
--
-- 这里只补一个确定缺失的权限：boxhilltravel_manager:order:export（订单导出），对应
-- B0 修复新增的 `POST /boxhilltravel_manager/order/export` 接口 + plus-ui 订单页的
-- "Export list" 按钮。其余订单相关权限（list/query/edit/refund）在生产库里应该已经
-- 随订单管理页一起建好了，这个脚本不碰它们，父级菜单直接按 perms =
-- 'boxhilltravel_manager:order:list' 去查，查不到的话这条按钮插入就是空操作（订单管理
-- 菜单本身本来就没有入库到这个仓库的 seed 脚本里，是后台直接建的）。
-- ----------------------------------------------------------------------------

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000002000001, '订单导出', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list'), 10, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:order:export', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL
WHERE EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:list')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:order:export');
