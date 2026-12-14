-- ----------------------------------------------------------------------------
-- 客户留言回复 holidays_contact_us_reply
-- 让客服可以直接在后台回复客户留言（Contact Us），而不必离开系统去发邮件再手动改状态。
-- 只需执行一次。
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `holidays_contact_us_reply` (
    `id`            bigint(20)    NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `contact_us_id` bigint(20)    NOT NULL COMMENT '留言ID，关联 holidays_customer_contact_us.id',
    `reply_body`    text          NOT NULL COMMENT '回复内容',
    `sent_to`       varchar(100)  DEFAULT NULL COMMENT '发送到的邮箱',
    `sent_at`       datetime      DEFAULT NULL COMMENT '发送时间',
    `send_status`   varchar(20)   DEFAULT NULL COMMENT '发送状态 SUCCESS/FAILED',
    `error_message` varchar(500)  DEFAULT NULL COMMENT '发送失败原因',
    `create_dept`   bigint(20)    DEFAULT NULL COMMENT '创建部门',
    `create_by`     bigint(20)    DEFAULT NULL COMMENT '创建者（回复的客服）',
    `create_time`   datetime      DEFAULT NULL COMMENT '创建时间',
    `update_by`     bigint(20)    DEFAULT NULL COMMENT '更新者',
    `update_time`   datetime      DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_contact_us_id` (`contact_us_id`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 DEFAULT CHARSET = utf8mb4 COMMENT = '客户留言回复记录';

ALTER TABLE `holidays_customer_contact_us`
    ADD COLUMN `last_replied_at` datetime NULL COMMENT '最近回复时间' AFTER `read_time`,
    ADD COLUMN `replied_by` bigint(20) NULL COMMENT '回复人（员工用户ID）' AFTER `last_replied_at`;

-- ----------------------------------------------------------------------------
-- 按钮权限：客户留言回复（挂在已有的 contact_us:list 菜单下）
-- ----------------------------------------------------------------------------

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark)
SELECT 1761400000010000001, '留言回复', (SELECT menu_id FROM sys_menu WHERE perms = 'boxhilltravel_manager:contact_us:list'), 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'boxhilltravel_manager:contact_us:reply', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), NULL, NULL, ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'boxhilltravel_manager:contact_us:reply');
