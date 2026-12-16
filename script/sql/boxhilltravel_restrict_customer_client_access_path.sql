-- ----------------------------------------------------------------------------
-- 收紧网站客户端（customer-facing sys_client）的 access_path
-- script/sql/ry_vue.sql 里的两个默认 sys_client（pc / app）都是 RuoYi 的示例数据，
-- BoxHillTravel 官网（holidays Nuxt 站点）实际登录用的客户端在生产库里是单独配置的，
-- 其 client_key/client_id 使用的是官网前端配置里的 'boxhilltravel_h5'
-- （见 holidays 仓库 nuxt.config.ts 里 NUXT_PUBLIC_CLIENT_ID 的默认值）。
--
-- 该客户端此前 access_path 为 NULL（不限制），意味着拿到它签发的 token 理论上能打到
-- 任何没有单独做 @SaCheckPermission 校验的后台接口。这里把它收紧到只允许访问客户端 API
-- 前缀 /api/v1/**。
--
-- 幂等：只在匹配到该客户端且 access_path 还没被设置时才更新，可以重复执行。
-- 注意：如果生产库里这个客户端的 client_key/client_id 实际不是 'boxhilltravel_h5'，
-- 请先用 `SELECT * FROM sys_client;` 核对一下真实值，再调整下面的 WHERE 条件。
-- ----------------------------------------------------------------------------

UPDATE sys_client
SET access_path = '/api/v1/**'
WHERE (client_key = 'boxhilltravel_h5' OR client_id = 'boxhilltravel_h5')
  AND (access_path IS NULL OR access_path = '');
