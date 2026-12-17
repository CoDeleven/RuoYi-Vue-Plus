-- ----------------------------------------------------------------------------
-- #153: content-only AI role (Step 1 of 3, backend part only)
--
-- This creates the ROLE and its permissions only. It does NOT create a user
-- account or a login token - per the issue's own instructions, and because
-- creating an account/access key is something that must be done directly by
-- a human in the admin UI, not scripted or handed over by an assistant.
--
-- To finish Step 1 yourself:
--   1. Run this script.
--   2. In the admin screen: System Management > User, create a new user
--      (e.g. "ai-content"), assign it ONLY the "Content AI" role created here,
--      and set its own password (or let it auto-generate one you store safely).
--   3. For a long-lived token, see your Sa-Token client config - a separate
--      client id for this account with a long `activeTimeout`/`timeout` is the
--      simplest option that stays revocable (disable the user, or kick its
--      session, to cut access immediately).
--   4. Hand the credentials to the owner outside of chat/GitHub/email, per the
--      issue's own instruction.
--
-- API encryption note: `api-decrypt.enabled: true` in application.yml only
-- encrypts endpoints explicitly annotated with `@ApiEncrypt`. Checked every
-- controller in this codebase - only AuthController (login), SysProfileController
-- and SysUserController use it. None of the content endpoints below are
-- annotated with it, so they already accept and return plain JSON today. No
-- encryption bypass is needed for this account.
--
-- Permissions granted: list/query/add/edit only (no `remove`) across the
-- content modules named in the issue, plus the OSS upload used for pictures.
-- Nothing for orders, customers, contact-us, reviews, system users/roles/menus,
-- monitoring, tools, workflow or payments, matching the issue's own scope.
-- Idempotent: safe to run more than once.
-- ----------------------------------------------------------------------------

INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761300000000000100, 'Content AI', 'content-ai', 100, '1', 1, 1, '0', '0', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Content-only account for an AI script to manage tours/countries via the API (#153). No order, customer, payment or system access.'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_key = 'content-ai');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.perms IN (
    'boxhilltravel_manager:tour:list', 'boxhilltravel_manager:tour:query', 'boxhilltravel_manager:tour:add', 'boxhilltravel_manager:tour:edit',
    'boxhilltravel_manager:tour_itinerary:list', 'boxhilltravel_manager:tour_itinerary:query', 'boxhilltravel_manager:tour_itinerary:add', 'boxhilltravel_manager:tour_itinerary:edit',
    'boxhilltravel_manager:tour_itinerary_activity:list', 'boxhilltravel_manager:tour_itinerary_activity:query', 'boxhilltravel_manager:tour_itinerary_activity:add', 'boxhilltravel_manager:tour_itinerary_activity:edit',
    'boxhilltravel_manager:tour_service_item:list', 'boxhilltravel_manager:tour_service_item:query', 'boxhilltravel_manager:tour_service_item:add', 'boxhilltravel_manager:tour_service_item:edit',
    'boxhilltravel_manager:departure:list', 'boxhilltravel_manager:departure:query', 'boxhilltravel_manager:departure:add', 'boxhilltravel_manager:departure:edit',
    'boxhilltravel_manager:destination:list', 'boxhilltravel_manager:destination:query', 'boxhilltravel_manager:destination:add', 'boxhilltravel_manager:destination:edit',
    'boxhilltravel_manager:destination_page_content:list', 'boxhilltravel_manager:destination_page_content:query', 'boxhilltravel_manager:destination_page_content:add', 'boxhilltravel_manager:destination_page_content:edit',
    'boxhilltravel_manager:destination_tag:list', 'boxhilltravel_manager:destination_tag:query', 'boxhilltravel_manager:destination_tag:add', 'boxhilltravel_manager:destination_tag:edit',
    'boxhilltravel_manager:featured_tour:list', 'boxhilltravel_manager:featured_tour:query', 'boxhilltravel_manager:featured_tour:add', 'boxhilltravel_manager:featured_tour:edit',
    'boxhilltravel-manager:hot_deal_tour:list', 'boxhilltravel-manager:hot_deal_tour:query', 'boxhilltravel-manager:hot_deal_tour:add', 'boxhilltravel-manager:hot_deal_tour:edit',
    'boxhilltravel_manager:home_banner:list', 'boxhilltravel_manager:home_banner:query', 'boxhilltravel_manager:home_banner:add', 'boxhilltravel_manager:home_banner:edit',
    'boxhilltravel_manager:faq_group:list', 'boxhilltravel_manager:faq_group:query', 'boxhilltravel_manager:faq_group:add', 'boxhilltravel_manager:faq_group:edit',
    'boxhilltravel_manager:faq_item:list', 'boxhilltravel_manager:faq_item:query', 'boxhilltravel_manager:faq_item:add', 'boxhilltravel_manager:faq_item:edit',
    'system:oss:upload'
)
WHERE r.role_key = 'content-ai'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);
