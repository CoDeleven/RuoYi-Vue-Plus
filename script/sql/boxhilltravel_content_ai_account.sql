-- ----------------------------------------------------------------------------
-- Content-only AI service account (#153, Step 1)
--
-- Creates a role scoped to BoxHillTravel content endpoints only (tours, itinerary,
-- destinations, departures, FAQ, home banner, picture upload) and a user on that role,
-- so a script can keep tours/countries up to date without the admin browser UI.
--
-- No order/customer/payment/system permission is granted. Grants are looked up by the
-- existing `perms` string on sys_menu (not hardcoded menu_id), the same pattern as
-- boxhilltravel_admin_permission_seed.sql, so this is safe to run even if a given
-- environment is missing one of these buttons -- that one grant is just a no-op.
--
-- `remove` is granted only for child/marketing content that is cheap to recreate and has
-- nothing else referencing it by id: tour_itinerary, tour_itinerary_activity,
-- tour_service_item, destination_page_content, destination_tag, featured_tour,
-- hot_deal_tour, home_banner, faq_group, faq_item. It is withheld for tour, departure and
-- destination themselves, since orders/departures reference a tour or destination by id and
-- deleting one out from under them is not safely reversible.
--
-- SECURITY: this migration does NOT set a usable password. The new user is created DISABLED
-- with the password column left at its default (empty), so nobody can log in with it. After
-- running this:
--   1. Log in as an existing admin and go to System > User Management.
--   2. Open "ai-content", use "Reset Password" to set a real password yourself, and change
--      its status to Normal.
--   3. Log in once via the normal admin login endpoint with that username/password (same
--      client the browser admin uses) to get a token. Save that token only on the owner's
--      own machine (e.g. ~/.boxhilltravel-admin-ai/credentials.json) -- never in git, chat
--      or email. The account's session lasts much longer than a normal staff login (see
--      boxhilltravel.auth.content-ai.timeout-seconds in application.yml) so the token does
--      not need to be refreshed often, but it stays revocable at any time by disabling the
--      user or forcing its session offline from System > Online Users.
-- ----------------------------------------------------------------------------

INSERT INTO sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761300000000009001, 'Content AI', 'content-ai', 20, '1', 1, 1, '0', '0', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Content-only service account for #153: tours, itinerary, destinations, departures, FAQ, home banner and picture upload only. No orders, customers or payments.'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_key = 'content-ai');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1761300000000009001, m.menu_id
FROM sys_menu m
WHERE m.perms IN (
    'boxhilltravel_manager:tour:list', 'boxhilltravel_manager:tour:query', 'boxhilltravel_manager:tour:add', 'boxhilltravel_manager:tour:edit',
    'boxhilltravel_manager:tour_itinerary:list', 'boxhilltravel_manager:tour_itinerary:query', 'boxhilltravel_manager:tour_itinerary:add', 'boxhilltravel_manager:tour_itinerary:edit', 'boxhilltravel_manager:tour_itinerary:remove',
    'boxhilltravel_manager:tour_itinerary_activity:list', 'boxhilltravel_manager:tour_itinerary_activity:query', 'boxhilltravel_manager:tour_itinerary_activity:add', 'boxhilltravel_manager:tour_itinerary_activity:edit', 'boxhilltravel_manager:tour_itinerary_activity:remove',
    'boxhilltravel_manager:tour_service_item:list', 'boxhilltravel_manager:tour_service_item:query', 'boxhilltravel_manager:tour_service_item:add', 'boxhilltravel_manager:tour_service_item:edit', 'boxhilltravel_manager:tour_service_item:remove',
    'boxhilltravel_manager:departure:list', 'boxhilltravel_manager:departure:query', 'boxhilltravel_manager:departure:add', 'boxhilltravel_manager:departure:edit',
    'boxhilltravel_manager:destination:list', 'boxhilltravel_manager:destination:query', 'boxhilltravel_manager:destination:add', 'boxhilltravel_manager:destination:edit',
    'boxhilltravel_manager:destination_page_content:list', 'boxhilltravel_manager:destination_page_content:query', 'boxhilltravel_manager:destination_page_content:add', 'boxhilltravel_manager:destination_page_content:edit', 'boxhilltravel_manager:destination_page_content:remove',
    'boxhilltravel_manager:destination_tag:list', 'boxhilltravel_manager:destination_tag:query', 'boxhilltravel_manager:destination_tag:add', 'boxhilltravel_manager:destination_tag:edit', 'boxhilltravel_manager:destination_tag:remove',
    'boxhilltravel_manager:featured_tour:list', 'boxhilltravel_manager:featured_tour:query', 'boxhilltravel_manager:featured_tour:add', 'boxhilltravel_manager:featured_tour:edit', 'boxhilltravel_manager:featured_tour:remove',
    'boxhilltravel-manager:hot_deal_tour:list', 'boxhilltravel-manager:hot_deal_tour:query', 'boxhilltravel-manager:hot_deal_tour:add', 'boxhilltravel-manager:hot_deal_tour:edit', 'boxhilltravel-manager:hot_deal_tour:remove',
    'boxhilltravel_manager:home_banner:list', 'boxhilltravel_manager:home_banner:query', 'boxhilltravel_manager:home_banner:add', 'boxhilltravel_manager:home_banner:edit', 'boxhilltravel_manager:home_banner:remove',
    'boxhilltravel_manager:faq_group:list', 'boxhilltravel_manager:faq_group:query', 'boxhilltravel_manager:faq_group:add', 'boxhilltravel_manager:faq_group:edit', 'boxhilltravel_manager:faq_group:remove',
    'boxhilltravel_manager:faq_item:list', 'boxhilltravel_manager:faq_item:query', 'boxhilltravel_manager:faq_item:add', 'boxhilltravel_manager:faq_item:edit', 'boxhilltravel_manager:faq_item:remove',
    'system:oss:upload'
)
AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1761300000000009001 AND rm.menu_id = m.menu_id
);

-- Status '1' = disabled. Password left at its column default (empty) -- see the handover
-- steps above. Never set a real password or its hash here.
INSERT INTO sys_user (user_id, dept_id, user_name, nick_name, user_type, email, phone_number, gender, avatar, status, del_flag, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761100000000009001, 1761000000000000103, 'ai-content', 'Content AI', 'sys_user', '', '', '2', NULL, '1', '0', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, 'Content-only service account for #153. Disabled until an admin sets its password via System > User Management > Reset Password.'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE user_name = 'ai-content');

INSERT INTO sys_user_role (user_id, role_id)
SELECT 1761100000000009001, 1761300000000009001
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_user_role WHERE user_id = 1761100000000009001 AND role_id = 1761300000000009001);
