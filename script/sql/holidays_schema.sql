-- holidays_* table schema (#38)
--
-- Schema-only dump (no customer data) of every holidays_* table, taken from the
-- production database so a fresh local MySQL 8 database can run the backend
-- and admin screen for local testing.
--
-- How to use:
--   1. Create an empty MySQL 8 database (e.g. `boxhilltravel`).
--   2. Run the base RuoYi schema scripts first: ry_vue.sql, ry_job.sql,
--      ry_workflow.sql, ry_ai.sql (same folder).
--   3. Run this file.
--   4. Optionally run the boxhilltravel_*.sql seed/menu scripts in this folder
--      if you also want the matching admin menu items, dict data, etc.
--
-- This file is MySQL 8 compatible as-is (plain CREATE TABLE statements, no
-- MariaDB-only syntax). It does not need to be run in the order of the
-- individual boxhilltravel_*.sql migration scripts already in this folder --
-- it already reflects their combined, final effect on each table.
--
-- NOTE: `holidays_tour_destination` below is reconstructed from the Java
-- entity (HolidaysTourDestination.java), not exported directly from
-- production -- it was missed in the original export. Columns/types should
-- match, but double check this one against the real table when convenient.

-- ----------------------------
-- holidays_contact_us_reply
-- ----------------------------
CREATE TABLE `holidays_contact_us_reply` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `contact_us_id` bigint NOT NULL COMMENT '留言ID，关联 holidays_customer_contact_us.id',
  `reply_body` text NOT NULL COMMENT '回复内容',
  `sent_to` varchar(100) DEFAULT NULL COMMENT '发送到的邮箱',
  `sent_at` datetime DEFAULT NULL COMMENT '发送时间',
  `send_status` varchar(20) DEFAULT NULL COMMENT '发送状态 SUCCESS/FAILED',
  `error_message` varchar(500) DEFAULT NULL COMMENT '发送失败原因',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者（回复的客服）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_contact_us_id` (`contact_us_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='客户留言回复记录';

-- ----------------------------
-- holidays_customer_contact_us
-- ----------------------------
CREATE TABLE `holidays_customer_contact_us` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  `full_name` varchar(100) NOT NULL COMMENT 'Full name',
  `email_address` varchar(100) NOT NULL COMMENT 'Email address',
  `phone_number` varchar(30) DEFAULT NULL COMMENT 'Phone number',
  `enquiry_type` varchar(50) DEFAULT NULL COMMENT 'Enquiry type',
  `message` text NOT NULL COMMENT 'Message',
  `ip_address` varchar(64) DEFAULT NULL COMMENT 'Client IP address',
  `read_status` tinyint NOT NULL DEFAULT '0' COMMENT '0 unread, 1 read',
  `read_time` datetime DEFAULT NULL COMMENT 'Read time',
  `handle_status` tinyint NOT NULL DEFAULT '0' COMMENT '0 new, 1 in progress, 2 resolved',
  `assignee_id` bigint DEFAULT NULL COMMENT 'staff member handling this enquiry',
  `staff_note` text COMMENT 'internal note, never shown or emailed to the customer',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '0 active, 1 soft-deleted',
  `enquiry_category` varchar(20) NOT NULL DEFAULT 'GENERAL' COMMENT 'GENERAL | TAILOR_MADE',
  `pipeline_status` varchar(20) NOT NULL DEFAULT 'NEW' COMMENT 'tailor-made pipeline stage, see EnquiryPipelineStatus',
  `customer_user_id` bigint DEFAULT NULL COMMENT 'linked website account (sys_user.user_id)',
  `destination` varchar(200) DEFAULT NULL COMMENT 'destination the customer wants',
  `tour_id` bigint DEFAULT NULL COMMENT 'tour the customer wants to customise',
  `travel_when` varchar(100) DEFAULT NULL COMMENT 'free text or month, e.g. Oct 2027',
  `start_date` date DEFAULT NULL COMMENT 'requested trip start date',
  `adults` int DEFAULT NULL COMMENT 'adult traveller count',
  `children` int DEFAULT NULL COMMENT 'child traveller count',
  `budget_per_person` varchar(50) DEFAULT NULL COMMENT 'free-text budget per person',
  `reply_channel` varchar(20) DEFAULT NULL COMMENT 'EMAIL | WHATSAPP',
  `lost_reason` varchar(30) DEFAULT NULL COMMENT 'see holidays_enquiry_lost_reason dict',
  `lost_note` varchar(500) DEFAULT NULL COMMENT 'required when lost_reason = OTHER',
  `order_id` bigint DEFAULT NULL COMMENT 'order created by converting this enquiry',
  `last_contact_time` datetime DEFAULT NULL COMMENT 'last time staff logged contact with the customer',
  `next_follow_up` date DEFAULT NULL COMMENT 'date staff should follow up by',
  `source_page` varchar(100) DEFAULT NULL COMMENT 'home | tailor-made | contact | tour page',
  `last_replied_at` datetime DEFAULT NULL COMMENT '最近回复时间',
  `replied_by` bigint DEFAULT NULL COMMENT '回复人（员工用户ID）',
  `create_time` datetime DEFAULT NULL COMMENT 'Create time',
  `update_time` datetime DEFAULT NULL COMMENT 'Update time',
  `messaging_app` varchar(20) DEFAULT NULL COMMENT 'Messaging app: WHATSAPP/WECHAT/TELEGRAM/LINE/VIBER/OTHER',
  `messaging_app_name` varchar(30) DEFAULT NULL COMMENT 'Messaging app name when messaging_app = OTHER',
  `messaging_id` varchar(60) DEFAULT NULL COMMENT 'Messaging ID or number',
  `preferred_contact_method` varchar(20) DEFAULT NULL COMMENT 'EMAIL/PHONE/WHATSAPP/WECHAT/OTHER_APP',
  `best_contact_time` varchar(20) DEFAULT NULL COMMENT 'ANY/MORNING/AFTERNOON/EVENING, customer local time',
  PRIMARY KEY (`id`),
  KEY `idx_read_status` (`read_status`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_pipeline` (`enquiry_category`,`pipeline_status`),
  KEY `idx_enquiry_customer` (`customer_user_id`),
  KEY `idx_enquiry_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Customer contact us records';

-- ----------------------------
-- holidays_customer_wishlist
-- ----------------------------
CREATE TABLE `holidays_customer_wishlist` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  `customer_user_id` bigint NOT NULL COMMENT 'Customer user id',
  `tour_id` bigint NOT NULL COMMENT 'Tour id',
  `create_dept` bigint DEFAULT NULL COMMENT 'Create dept',
  `create_by` bigint DEFAULT NULL COMMENT 'Create by',
  `create_time` datetime DEFAULT NULL COMMENT 'Create time',
  `update_by` bigint DEFAULT NULL COMMENT 'Update by',
  `update_time` datetime DEFAULT NULL COMMENT 'Update time',
  `remark` varchar(500) DEFAULT NULL COMMENT 'Remark',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_holidays_customer_wishlist_user_tour` (`customer_user_id`,`tour_id`),
  KEY `idx_holidays_customer_wishlist_user_time` (`customer_user_id`,`create_time`),
  KEY `idx_holidays_customer_wishlist_tour` (`tour_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Customer wishlist';

-- ----------------------------
-- holidays_departure
-- ----------------------------
CREATE TABLE `holidays_departure` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tour_id` bigint NOT NULL COMMENT '线路ID',
  `departure_date` date NOT NULL COMMENT '出发日期',
  `return_date` date NOT NULL COMMENT '返程日期',
  `duration_days` int NOT NULL COMMENT '行程天数',
  `departure_type` tinyint NOT NULL DEFAULT '1' COMMENT '团期类型 1固定 2不固定',
  `max_capacity` int NOT NULL COMMENT '核载人数',
  `min_capacity` int DEFAULT NULL COMMENT '最小成团人数',
  `booked_count` int NOT NULL DEFAULT '0' COMMENT '已预订人数',
  `available_count` int NOT NULL COMMENT '剩余名额',
  `base_price` decimal(10,2) NOT NULL COMMENT '原价',
  `sale_price` decimal(10,2) NOT NULL COMMENT '售价',
  `discount_rate` decimal(3,2) DEFAULT NULL COMMENT '折扣率',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 1可预订 2已满 3已结束 4已取消',
  `sales_closed` tinyint(1) NOT NULL DEFAULT '0' COMMENT 'stops new bookings without changing status (#238 B1)',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tour_date` (`tour_id`,`departure_date`),
  KEY `idx_departure_date_status` (`departure_date`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='团期表';

-- ----------------------------
-- holidays_departure_inventory
-- ----------------------------
CREATE TABLE `holidays_departure_inventory` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `departure_id` bigint NOT NULL COMMENT '团期ID',
  `total_seats` int NOT NULL COMMENT '总座位',
  `occupied_seats` int NOT NULL DEFAULT '0' COMMENT '已占用',
  `available_seats` int NOT NULL COMMENT '可用座位',
  `version` int NOT NULL DEFAULT '0' COMMENT '版本号(乐观锁)',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_departure` (`departure_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='团期库存表';

-- ----------------------------
-- holidays_destination
-- ----------------------------
CREATE TABLE `holidays_destination` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '目的地ID',
  `name` varchar(100) NOT NULL COMMENT '目的地名称',
  `name_en` varchar(100) DEFAULT NULL COMMENT '目的地英文名称',
  `parent_id` bigint DEFAULT '0' COMMENT '父级ID，0表示顶级（大洲）',
  `level` tinyint NOT NULL COMMENT '层级：1大洲 2国家 3城市',
  `place_type` varchar(32) DEFAULT NULL COMMENT 'Level-3 place type: Province, State, Region, City, Area...',
  `admin_parent_id` bigint DEFAULT NULL COMMENT 'In province: level-3 province/state/region a City or Area lies in',
  `slug` varchar(128) DEFAULT NULL COMMENT 'Optional fixed web-address part',
  `image` varchar(500) DEFAULT NULL COMMENT '封面图URL',
  `description` varchar(1024) DEFAULT NULL,
  `sort` int DEFAULT '0' COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用 1启用',
  `deleted_at` datetime DEFAULT NULL COMMENT '删除时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_parent_id` (`parent_id`),
  KEY `idx_level` (`level`),
  KEY `idx_status` (`status`),
  KEY `idx_deleted` (`deleted_at`),
  KEY `idx_destination_parent_status` (`parent_id`,`status`),
  KEY `idx_destination_admin_parent` (`admin_parent_id`),
  KEY `idx_destination_name_en` (`name_en`(64))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='目的地分类表';

-- ----------------------------
-- holidays_destination_geo_added
-- ----------------------------
CREATE TABLE `holidays_destination_geo_added` (
  `id` bigint NOT NULL,
  `added_at` datetime NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='City/Area rows added by the 2026-12 geography migration';

-- ----------------------------
-- holidays_destination_geo_backup
-- ----------------------------
CREATE TABLE `holidays_destination_geo_backup` (
  `id` bigint NOT NULL,
  `name` varchar(255) DEFAULT NULL,
  `name_en` varchar(255) DEFAULT NULL,
  `parent_id` bigint DEFAULT NULL,
  `level` bigint DEFAULT NULL,
  `status` bigint DEFAULT NULL,
  `place_type` varchar(32) DEFAULT NULL,
  `admin_parent_id` bigint DEFAULT NULL,
  `backed_up_at` datetime NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Destination rows before the 2026-12 geography migration';

-- ----------------------------
-- holidays_destination_geo_hide_list
-- ----------------------------
CREATE TABLE `holidays_destination_geo_hide_list` (
  `id` bigint NOT NULL,
  `reason` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Rows the 2026-12 geography migration hides';

-- ----------------------------
-- holidays_destination_page_content
-- ----------------------------
CREATE TABLE `holidays_destination_page_content` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  `destination_id` bigint NOT NULL COMMENT 'Country destination id',
  `currency_dict_value` varchar(100) DEFAULT NULL COMMENT 'holidays_currency_unit.dict_value',
  `language_dict_value` varchar(100) DEFAULT NULL COMMENT 'holidays_destination_language.dict_value',
  `time_zone_dict_value` varchar(100) DEFAULT NULL COMMENT 'holidays_destination_time_zone.dict_value',
  `visa` varchar(100) DEFAULT NULL COMMENT 'Visa short value',
  `visa_title` varchar(200) DEFAULT NULL COMMENT 'Visa title',
  `visa_note` text COMMENT 'Visa note',
  `introduction_json` text COMMENT 'Introduction paragraphs JSON',
  `highlights_json` text COMMENT 'Highlights JSON',
  `cities_json` text COMMENT 'Cities and attractions JSON',
  `practical_info_json` text COMMENT 'Practical info JSON',
  `status` bigint NOT NULL DEFAULT '0' COMMENT '0 draft, 1 published',
  `create_dept` bigint DEFAULT NULL COMMENT 'Create dept',
  `create_by` bigint DEFAULT NULL COMMENT 'Create by',
  `create_time` datetime DEFAULT NULL COMMENT 'Create time',
  `update_by` bigint DEFAULT NULL COMMENT 'Update by',
  `update_time` datetime DEFAULT NULL COMMENT 'Update time',
  `remark` varchar(500) DEFAULT NULL COMMENT 'Remark',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_holidays_destination_page_content_destination` (`destination_id`),
  KEY `idx_holidays_destination_page_content_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Destination country page content';

-- ----------------------------
-- holidays_destination_tag_rel
-- ----------------------------
CREATE TABLE `holidays_destination_tag_rel` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `destination_id` bigint NOT NULL COMMENT '目的地ID',
  `dict_value` varchar(100) NOT NULL COMMENT 'sys_dict_data.dict_value',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '展示顺序，数值越小越靠前',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_destination_dict_code` (`destination_id`,`dict_value`),
  UNIQUE KEY `uk_holidays_destination_tag_rel_destination_dict` (`destination_id`,`dict_value`),
  KEY `idx_destination_id` (`destination_id`),
  KEY `idx_dict_code` (`dict_value`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='目的地标签关联表';

-- ----------------------------
-- holidays_destination_tag_rel_geo_backup
-- ----------------------------
CREATE TABLE `holidays_destination_tag_rel_geo_backup` (
  `id` bigint NOT NULL,
  `destination_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Popular/Featured links before the 2026-12 geography migration';

-- ----------------------------
-- holidays_enquiry_note
-- ----------------------------
CREATE TABLE `holidays_enquiry_note` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  `enquiry_id` bigint NOT NULL COMMENT 'holidays_customer_contact_us.id',
  `note_type` varchar(20) NOT NULL COMMENT 'NOTE | CALL | EMAIL | WHATSAPP | STATUS | SYSTEM',
  `content` text NOT NULL,
  `status_from` varchar(20) DEFAULT NULL,
  `status_to` varchar(20) DEFAULT NULL,
  `create_by` bigint DEFAULT NULL COMMENT 'staff user id; null for a system-generated row',
  `create_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_enquiry_time` (`enquiry_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Tailor-made enquiry activity log (#142)';

-- ----------------------------
-- holidays_faq_group
-- ----------------------------
CREATE TABLE `holidays_faq_group` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `group_name` varchar(100) NOT NULL COMMENT '分组名称',
  `icon` varchar(50) DEFAULT '' COMMENT '分组图标(emoji)',
  `sort_order` int DEFAULT '0' COMMENT '排序',
  `status` char(1) DEFAULT '0' COMMENT '状态（0启用 1停用）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_dept` bigint DEFAULT NULL,
  `module` int NOT NULL DEFAULT '1' COMMENT 'FAQ module dict value: holidays_faq_module',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='FAQ分组表';

-- ----------------------------
-- holidays_faq_item
-- ----------------------------
CREATE TABLE `holidays_faq_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `group_id` bigint NOT NULL COMMENT '分组ID',
  `question` varchar(500) NOT NULL COMMENT '问题',
  `answer` text COMMENT '答案(支持HTML)',
  `sort_order` int DEFAULT '0' COMMENT '排序',
  `status` char(1) DEFAULT '0' COMMENT '状态（0启用 1停用）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_dept` bigint DEFAULT NULL,
  `module` int NOT NULL DEFAULT '1' COMMENT 'FAQ module dict value: holidays_faq_module',
  PRIMARY KEY (`id`),
  KEY `idx_group_id` (`group_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='FAQ条目表';

-- ----------------------------
-- holidays_featured_tour
-- ----------------------------
CREATE TABLE `holidays_featured_tour` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tour_id` bigint NOT NULL COMMENT '线路ID，引用 holidays_tour.id',
  `sort_order` int NOT NULL DEFAULT '1' COMMENT '展示顺序，数值越小越靠前',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tour_id` (`tour_id`),
  KEY `idx_sort_order` (`sort_order`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='精选线路表';

-- ----------------------------
-- holidays_home_banner
-- ----------------------------
CREATE TABLE `holidays_home_banner` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `image` varchar(255) DEFAULT NULL COMMENT '图片地址(OSS id)',
  `alt_text` varchar(255) DEFAULT NULL COMMENT '图片描述',
  `title` varchar(255) DEFAULT NULL COMMENT '标题',
  `subtitle` varchar(255) DEFAULT NULL COMMENT '副标题',
  `link_url` varchar(500) DEFAULT NULL COMMENT '跳转链接',
  `sort_order` int NOT NULL DEFAULT '1' COMMENT '展示顺序，数值越小越靠前',
  `status` bigint NOT NULL DEFAULT '1' COMMENT '状态 0停用 1启用',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_sort_order` (`sort_order`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='首页轮播图表';

-- ----------------------------
-- holidays_hot_deal_tour
-- ----------------------------
CREATE TABLE `holidays_hot_deal_tour` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tour_id` bigint NOT NULL COMMENT '线路ID，引用 holidays_tour.id',
  `sort_order` int NOT NULL DEFAULT '1' COMMENT '展示顺序，数值越小越靠前',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tour_id` (`tour_id`),
  KEY `idx_sort_order` (`sort_order`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='热卖线路表';

-- ----------------------------
-- holidays_order
-- ----------------------------
CREATE TABLE `holidays_order` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Order ID',
  `order_no` varchar(64) NOT NULL COMMENT 'Order number',
  `customer_user_id` bigint NOT NULL COMMENT 'Customer sys_user ID',
  `customer_username` varchar(128) DEFAULT NULL COMMENT 'Customer username snapshot',
  `customer_email` varchar(128) DEFAULT NULL COMMENT 'Customer email snapshot',
  `tour_id` bigint NOT NULL COMMENT 'Tour ID',
  `tour_code` varchar(64) DEFAULT NULL COMMENT 'Tour code snapshot',
  `tour_name` varchar(255) NOT NULL COMMENT 'Tour name snapshot',
  `tour_cover_image` varchar(512) DEFAULT NULL COMMENT 'Tour cover image snapshot',
  `departure_id` bigint NOT NULL COMMENT 'Departure ID',
  `departure_date` date DEFAULT NULL COMMENT 'Departure date snapshot',
  `return_date` date DEFAULT NULL COMMENT 'Return date snapshot',
  `traveler_count` int NOT NULL COMMENT 'Traveller count',
  `single_rooms` int NOT NULL DEFAULT '0' COMMENT 'Number of single rooms booked (0..traveler_count)',
  `room_share` tinyint(1) NOT NULL DEFAULT '0' COMMENT '1 = one traveller shares a room (guaranteed same-gender match, no extra cost)',
  `currency` varchar(16) DEFAULT 'AUD' COMMENT 'Currency',
  `unit_price` decimal(12,2) DEFAULT '0.00' COMMENT 'Unit price',
  `tour_amount` decimal(12,2) DEFAULT '0.00' COMMENT 'Tour amount',
  `single_supplement` decimal(18,2) DEFAULT NULL COMMENT 'Single supplement per single room, snapshot of holidays_tour.single_supplement',
  `single_supplement_amount` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT 'single_rooms x single_supplement',
  `extras_amount` decimal(12,2) DEFAULT '0.00' COMMENT 'Extras amount',
  `total_amount` decimal(12,2) DEFAULT '0.00' COMMENT 'Total amount',
  `paid_amount` decimal(12,2) DEFAULT '0.00' COMMENT 'Paid amount',
  `refunded_amount` decimal(18,2) NOT NULL DEFAULT '0.00',
  `payment_deadline` datetime DEFAULT NULL,
  `status` tinyint NOT NULL DEFAULT '0' COMMENT 'Order status (0 pending payment 1 paid 2 confirmed 3 completed 4 cancelled 5 refunded)',
  `contact_name` varchar(128) DEFAULT NULL COMMENT 'Contact name',
  `contact_email` varchar(128) DEFAULT NULL COMMENT 'Contact email',
  `contact_phone` varchar(64) DEFAULT NULL COMMENT 'Contact phone',
  `contact_address` varchar(255) DEFAULT NULL COMMENT 'Contact address',
  `contact_city` varchar(128) DEFAULT NULL COMMENT 'Contact city',
  `contact_region` varchar(128) DEFAULT NULL COMMENT 'Contact region',
  `contact_postal_code` varchar(32) DEFAULT NULL COMMENT 'Contact postal code',
  `contact_country` varchar(128) DEFAULT NULL COMMENT 'Contact country',
  `terms_accepted` bit(1) DEFAULT b'0' COMMENT 'Terms accepted',
  `remark` varchar(500) DEFAULT NULL COMMENT 'Remark',
  `staff_remark` varchar(2000) DEFAULT NULL COMMENT 'internal note, staff only',
  `traveler_status` varchar(20) NOT NULL DEFAULT 'INCOMPLETE' COMMENT 'INCOMPLETE | PENDING_CONFIRMATION | CONFIRMED',
  `traveler_confirmed_at` datetime DEFAULT NULL,
  `traveler_confirmed_by` bigint DEFAULT NULL COMMENT 'customer_user_id when the customer confirmed; null for a staff or system lock',
  `traveler_lock_deadline` date DEFAULT NULL COMMENT 'departure_date - 30 days',
  `traveler_reminder_14_sent_at` datetime DEFAULT NULL,
  `traveler_reminder_7_sent_at` datetime DEFAULT NULL,
  `payment_plan` varchar(20) NOT NULL DEFAULT 'FULL' COMMENT 'FULL | DEPOSIT',
  `deposit_amount` decimal(12,2) DEFAULT NULL COMMENT 'Amount charged up front on a DEPOSIT-plan order',
  `balance_amount` decimal(12,2) DEFAULT NULL COMMENT 'total_amount - deposit_amount on a DEPOSIT-plan order',
  `balance_due_date` date DEFAULT NULL,
  `balance_reminder_14_sent_at` datetime DEFAULT NULL,
  `balance_reminder_3_sent_at` datetime DEFAULT NULL,
  `balance_reminder_due_sent_at` datetime DEFAULT NULL,
  `balance_overdue_notified_at` datetime DEFAULT NULL COMMENT 'Set once the balance is found unpaid past its due date; the order is never auto-cancelled',
  `policy_code` varchar(30) DEFAULT NULL COMMENT 'Cancellation policy code at checkout, e.g. STD-2026-12-10',
  `create_dept` bigint DEFAULT NULL COMMENT 'Create dept',
  `create_by` bigint DEFAULT NULL COMMENT 'Create by',
  `create_time` datetime DEFAULT NULL COMMENT 'Create time',
  `update_by` bigint DEFAULT NULL COMMENT 'Update by',
  `update_time` datetime DEFAULT NULL COMMENT 'Update time',
  `contact_messaging_app` varchar(20) DEFAULT NULL COMMENT 'Messaging app: WHATSAPP/WECHAT/TELEGRAM/LINE/VIBER/OTHER',
  `contact_messaging_app_name` varchar(30) DEFAULT NULL COMMENT 'Messaging app name when contact_messaging_app = OTHER',
  `contact_messaging_id` varchar(60) DEFAULT NULL COMMENT 'Messaging ID or number',
  `contact_preferred_method` varchar(20) NOT NULL DEFAULT 'EMAIL' COMMENT 'EMAIL/PHONE/WHATSAPP/WECHAT/OTHER_APP',
  `contact_best_time` varchar(20) DEFAULT NULL COMMENT 'ANY/MORNING/AFTERNOON/EVENING, customer local time',
  `order_type` varchar(20) NOT NULL DEFAULT 'STANDARD' COMMENT 'STANDARD | TAILOR_MADE',
  `enquiry_id` bigint DEFAULT NULL COMMENT 'enquiry this order was converted from',
  `proposal_version_id` bigint DEFAULT NULL COMMENT 'accepted proposal version this order was created from (#142 Step 2)',
  `non_refundable_amount` decimal(18,2) NOT NULL DEFAULT '0.00' COMMENT 'supplier items paid in full with the deposit, never refunded',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_holidays_order_no` (`order_no`),
  UNIQUE KEY `uk_holidays_order_order_no` (`order_no`),
  KEY `idx_holidays_order_customer` (`customer_user_id`),
  KEY `idx_holidays_order_tour` (`tour_id`),
  KEY `idx_holidays_order_departure` (`departure_id`),
  KEY `idx_holidays_order_status` (`status`),
  KEY `idx_holidays_order_create_time` (`create_time`),
  KEY `idx_status_departure_date` (`status`,`departure_date`),
  KEY `idx_status_create_time` (`status`,`create_time`),
  KEY `idx_departure_id_status` (`departure_id`,`status`),
  KEY `idx_status_balance_due_date` (`status`,`balance_due_date`),
  KEY `idx_order_type` (`order_type`),
  KEY `idx_order_enquiry` (`enquiry_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Customer booking order';

-- ----------------------------
-- holidays_order_document
-- ----------------------------
CREATE TABLE `holidays_order_document` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  `order_id` bigint NOT NULL COMMENT 'holidays_order.id',
  `oss_id` bigint NOT NULL COMMENT 'sys_oss.oss_id',
  `label` varchar(100) DEFAULT NULL COMMENT 'e.g. "E-ticket", "Visa invitation letter"',
  `document_type` varchar(30) DEFAULT NULL COMMENT 'e.g. VOUCHER, TICKET, VISA, OTHER',
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Order vouchers and travel documents';

-- ----------------------------
-- holidays_order_event
-- ----------------------------
CREATE TABLE `holidays_order_event` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `status_from` tinyint DEFAULT NULL COMMENT 'null when the event is not a status change',
  `status_to` tinyint DEFAULT NULL,
  `event_type` varchar(30) NOT NULL COMMENT 'STATUS_CHANGE | TRAVELER_EDITED | NOTE',
  `note` varchar(1000) DEFAULT NULL,
  `actor_user_id` bigint DEFAULT NULL COMMENT 'null for a system/scheduler/webhook-triggered event',
  `create_time` datetime NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_order_event_order` (`order_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- holidays_order_extra
-- ----------------------------
CREATE TABLE `holidays_order_extra` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Order extra ID',
  `order_id` bigint NOT NULL COMMENT 'Order ID',
  `extra_type` varchar(64) NOT NULL COMMENT 'Extra type',
  `ref_id` bigint DEFAULT NULL COMMENT 'Reference ID',
  `title` varchar(255) DEFAULT NULL COMMENT 'Title',
  `description` varchar(1000) DEFAULT NULL COMMENT 'Description',
  `amount` decimal(12,2) DEFAULT '0.00' COMMENT 'Amount',
  `quantity` int DEFAULT '1' COMMENT 'Quantity',
  `metadata` text COMMENT 'Metadata',
  `create_dept` bigint DEFAULT NULL COMMENT 'Create dept',
  `create_by` bigint DEFAULT NULL COMMENT 'Create by',
  `create_time` datetime DEFAULT NULL COMMENT 'Create time',
  `update_by` bigint DEFAULT NULL COMMENT 'Update by',
  `update_time` datetime DEFAULT NULL COMMENT 'Update time',
  PRIMARY KEY (`id`),
  KEY `idx_holidays_order_extra_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Customer booking extras';

-- ----------------------------
-- holidays_order_payment
-- ----------------------------
CREATE TABLE `holidays_order_payment` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment ID',
  `order_id` bigint NOT NULL COMMENT 'Order ID',
  `payment_no` varchar(64) NOT NULL COMMENT 'Payment number',
  `payment_method` varchar(64) DEFAULT NULL COMMENT 'Payment method',
  `payment_type` varchar(20) NOT NULL DEFAULT 'FULL' COMMENT 'FULL | DEPOSIT | BALANCE',
  `stripe_checkout_session_id` varchar(255) DEFAULT NULL,
  `checkout_url` varchar(1000) DEFAULT NULL,
  `stripe_payment_intent_id` varchar(255) DEFAULT NULL,
  `amount` decimal(12,2) DEFAULT '0.00' COMMENT 'Payment amount',
  `amount_minor` bigint DEFAULT NULL,
  `checkout_expires_at` datetime DEFAULT NULL,
  `failure_code` varchar(255) DEFAULT NULL,
  `currency` varchar(16) DEFAULT 'AUD' COMMENT 'Currency',
  `status` varchar(32) NOT NULL DEFAULT 'PENDING' COMMENT 'Payment status',
  `paid_time` datetime DEFAULT NULL COMMENT 'Paid time',
  `create_dept` bigint DEFAULT NULL COMMENT 'Create dept',
  `create_by` bigint DEFAULT NULL COMMENT 'Create by',
  `create_time` datetime DEFAULT NULL COMMENT 'Create time',
  `update_by` bigint DEFAULT NULL COMMENT 'Update by',
  `update_time` datetime DEFAULT NULL COMMENT 'Update time',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_holidays_order_payment_no` (`payment_no`),
  UNIQUE KEY `uk_holidays_order_payment_checkout_session` (`stripe_checkout_session_id`),
  UNIQUE KEY `uk_holidays_order_payment_payment_intent` (`stripe_payment_intent_id`),
  KEY `idx_holidays_order_payment_order` (`order_id`),
  KEY `idx_status_paid_time` (`status`,`paid_time`),
  KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Customer booking payment placeholder';

-- ----------------------------
-- holidays_order_refund
-- ----------------------------
CREATE TABLE `holidays_order_refund` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `payment_id` bigint NOT NULL,
  `stripe_refund_id` varchar(255) DEFAULT NULL,
  `amount` decimal(18,2) NOT NULL,
  `amount_minor` bigint NOT NULL,
  `currency` varchar(10) NOT NULL,
  `status` varchar(32) NOT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_holidays_order_refund_stripe_id` (`stripe_refund_id`),
  KEY `idx_holidays_order_refund_order_id` (`order_id`),
  KEY `idx_status_create_time` (`status`,`create_time`),
  KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- holidays_order_traveler
-- ----------------------------
CREATE TABLE `holidays_order_traveler` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Traveller ID',
  `order_id` bigint NOT NULL COMMENT 'Order ID',
  `traveler_no` int NOT NULL COMMENT 'Traveller sequence',
  `primary_traveler` bit(1) DEFAULT b'0' COMMENT 'Primary traveller',
  `title` varchar(32) DEFAULT NULL COMMENT 'Title',
  `gender` varchar(16) DEFAULT NULL COMMENT 'MALE / FEMALE / OTHER; required for the room-share traveller',
  `first_name` varchar(128) NOT NULL COMMENT 'First name',
  `middle_name` varchar(128) DEFAULT NULL COMMENT 'Middle name',
  `last_name` varchar(128) NOT NULL COMMENT 'Last name',
  `no_middle_name` bit(1) DEFAULT b'0' COMMENT 'No middle name',
  `date_of_birth` date DEFAULT NULL COMMENT 'Date of birth',
  `email` varchar(128) DEFAULT NULL COMMENT 'Email',
  `phone` varchar(64) DEFAULT NULL COMMENT 'Phone',
  `place_of_birth` varchar(128) DEFAULT NULL COMMENT 'Place of birth',
  `nationality` varchar(128) DEFAULT NULL COMMENT 'Nationality',
  `passport_number` varchar(128) DEFAULT NULL COMMENT 'Passport number',
  `passport_expiry_date` date DEFAULT NULL COMMENT 'Passport expiry date',
  `address` varchar(255) DEFAULT NULL COMMENT 'Address',
  `city` varchar(128) DEFAULT NULL COMMENT 'City',
  `region` varchar(128) DEFAULT NULL COMMENT 'Region',
  `postal_code` varchar(32) DEFAULT NULL COMMENT 'Postal code',
  `country` varchar(128) DEFAULT NULL COMMENT 'Country',
  `create_dept` bigint DEFAULT NULL COMMENT 'Create dept',
  `create_by` bigint DEFAULT NULL COMMENT 'Create by',
  `create_time` datetime DEFAULT NULL COMMENT 'Create time',
  `update_by` bigint DEFAULT NULL COMMENT 'Update by',
  `update_time` datetime DEFAULT NULL COMMENT 'Update time',
  PRIMARY KEY (`id`),
  KEY `idx_holidays_order_traveler_order` (`order_id`),
  KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Customer booking travellers';

-- ----------------------------
-- holidays_review
-- ----------------------------
CREATE TABLE `holidays_review` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Review ID',
  `tour_id` bigint NOT NULL COMMENT 'Tour ID',
  `order_id` bigint DEFAULT NULL COMMENT 'Order ID for verified customer review',
  `customer_user_id` bigint DEFAULT NULL COMMENT 'Customer sys_user ID',
  `nickname` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT 'Reviewer nickname snapshot',
  `avatar` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT 'Reviewer avatar snapshot; OSS ID or URL',
  `title` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT 'Review title',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT 'Review content',
  `rating` tinyint NOT NULL COMMENT 'Rating 1-5',
  `source` tinyint NOT NULL DEFAULT '1' COMMENT 'Source 1 manager 2 customer',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT 'Status 0 pending 1 published 2 rejected',
  `featured` tinyint NOT NULL DEFAULT '0' COMMENT 'Featured on home page 1 yes 0 no',
  `sort_order` int DEFAULT '0' COMMENT 'Featured sort order',
  `published_at` datetime DEFAULT NULL COMMENT 'Published time',
  `reject_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT 'Reject reason',
  `create_dept` bigint DEFAULT NULL COMMENT 'Create dept',
  `create_by` bigint DEFAULT NULL COMMENT 'Create by',
  `create_time` datetime DEFAULT NULL COMMENT 'Create time',
  `update_by` bigint DEFAULT NULL COMMENT 'Update by',
  `update_time` datetime DEFAULT NULL COMMENT 'Update time',
  PRIMARY KEY (`id`),
  KEY `idx_holidays_review_tour_status_published` (`tour_id`,`status`,`published_at`),
  KEY `idx_holidays_review_customer_tour` (`customer_user_id`,`tour_id`),
  KEY `idx_holidays_review_featured_status_sort` (`featured`,`status`,`sort_order`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Tour review';

-- ----------------------------
-- holidays_tm_proposal
-- ----------------------------
CREATE TABLE `holidays_tm_proposal` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  `proposal_no` varchar(30) NOT NULL COMMENT 'e.g. TM2612090001',
  `access_token` varchar(43) NOT NULL COMMENT 'random token for the public view-without-login link (#240)',
  `enquiry_id` bigint NOT NULL COMMENT 'holidays_customer_contact_us.id',
  `customer_user_id` bigint DEFAULT NULL COMMENT 'sys_user.user_id once linked',
  `title` varchar(200) NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT | SENT | CHANGES_REQUESTED | ACCEPTED | EXPIRED | WITHDRAWN',
  `current_version_id` bigint DEFAULT NULL COMMENT 'latest SENT version',
  `accepted_version_id` bigint DEFAULT NULL,
  `order_id` bigint DEFAULT NULL,
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_proposal_no` (`proposal_no`),
  UNIQUE KEY `uk_tm_proposal_access_token` (`access_token`),
  KEY `idx_tm_proposal_enquiry` (`enquiry_id`),
  KEY `idx_tm_proposal_customer` (`customer_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Tailor-made proposal header (#142 Step 2)';

-- ----------------------------
-- holidays_tm_proposal_day
-- ----------------------------
CREATE TABLE `holidays_tm_proposal_day` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  `version_id` bigint NOT NULL,
  `day_number` int NOT NULL,
  `day_date` date DEFAULT NULL,
  `title` varchar(200) NOT NULL,
  `description` text,
  `from_destination_id` bigint DEFAULT NULL,
  `to_destination_id` bigint DEFAULT NULL,
  `meals` varchar(50) DEFAULT NULL,
  `hotel_name` varchar(200) DEFAULT NULL,
  `hotel_level` varchar(20) DEFAULT NULL COMMENT 'override for this night only',
  `activities` json DEFAULT NULL COMMENT '[{"title":"…","subtitle":"…","description":"…","icon":"…"}]',
  `image_url` varchar(500) DEFAULT NULL,
  `sort_order` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_tm_proposal_day_version` (`version_id`,`day_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One day of a proposal version itinerary (#142 Step 2)';

-- ----------------------------
-- holidays_tm_proposal_version
-- ----------------------------
CREATE TABLE `holidays_tm_proposal_version` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  `proposal_id` bigint NOT NULL,
  `version_no` int NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT | SENT | SUPERSEDED | CHANGES_REQUESTED | ACCEPTED | EXPIRED',
  `based_on_tour_id` bigint DEFAULT NULL,
  `start_date` date DEFAULT NULL,
  `end_date` date DEFAULT NULL,
  `nights` int DEFAULT NULL,
  `adults` int NOT NULL DEFAULT '1',
  `children` int NOT NULL DEFAULT '0',
  `hotel_level` varchar(20) DEFAULT NULL COMMENT 'STANDARD_3 | SUPERIOR_4 | DELUXE_5 | MIXED (dict holidays_hotel_level)',
  `hotel_notes` varchar(500) DEFAULT NULL,
  `room_arrangement` varchar(200) DEFAULT NULL,
  `intro_text` text,
  `inclusions` json DEFAULT NULL,
  `exclusions` json DEFAULT NULL,
  `currency` varchar(10) NOT NULL DEFAULT 'USD',
  `total_price` decimal(18,2) NOT NULL DEFAULT '0.00',
  `price_per_person` decimal(18,2) DEFAULT NULL COMMENT 'display only, computed server-side',
  `non_refundable_amount` decimal(18,2) NOT NULL DEFAULT '0.00',
  `non_refundable_items` json DEFAULT NULL COMMENT '[{"label":"…","amount":420.00}]',
  `deposit_per_person` decimal(18,2) DEFAULT NULL COMMENT 'snapshot of config at send time',
  `cancellation_policy_code` varchar(30) NOT NULL DEFAULT 'TAILOR_MADE',
  `valid_days` int NOT NULL DEFAULT '14',
  `sent_time` datetime DEFAULT NULL,
  `valid_until` datetime DEFAULT NULL,
  `customer_message` text,
  `internal_note` text COMMENT 'never returned by the public API',
  `change_request` text,
  `change_request_time` datetime DEFAULT NULL,
  `accepted_time` datetime DEFAULT NULL,
  `accepted_by_user_id` bigint DEFAULT NULL,
  `accepted_ip` varchar(64) DEFAULT NULL,
  `terms_version` varchar(30) DEFAULT NULL,
  `view_count` int NOT NULL DEFAULT '0',
  `first_viewed_time` datetime DEFAULT NULL,
  `reminder_sent_time` datetime DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_proposal_version` (`proposal_id`,`version_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Tailor-made proposal version, immutable once SENT (#142 Step 2)';

-- ----------------------------
-- holidays_tour
-- ----------------------------
CREATE TABLE `holidays_tour` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '线路ID',
  `code` varchar(32) NOT NULL COMMENT '线路代码(唯一)',
  `name` varchar(200) NOT NULL COMMENT '线路名称',
  `description` text COMMENT '描述',
  `duration_days` int NOT NULL COMMENT '行程天数',
  `travel_style` tinyint NOT NULL COMMENT '旅行风格',
  `service_level` tinyint NOT NULL COMMENT '服务等级',
  `physical_rating` tinyint NOT NULL COMMENT '线路强度 1-5',
  `trip_type` tinyint NOT NULL COMMENT '线路类型',
  `min_age` tinyint DEFAULT NULL COMMENT '最小年龄',
  `base_price` decimal(10,2) NOT NULL COMMENT '基础价格',
  `sale_price` decimal(10,2) NOT NULL COMMENT '销售价格',
  `single_supplement` decimal(12,2) DEFAULT NULL COMMENT 'Single Supplement',
  `cancellation_policy_code` varchar(30) DEFAULT NULL COMMENT 'e.g. STD-2026-12-10; null = current standard policy',
  `deposit_per_person` decimal(12,2) DEFAULT NULL COMMENT 'Deposit per traveller for this tour; null = global default',
  `currency` varchar(3) DEFAULT 'USD' COMMENT '货币',
  `cover_image` varchar(500) DEFAULT NULL COMMENT '封面图URL',
  `map_image` varchar(500) DEFAULT NULL COMMENT '地图URL',
  `video_url` varchar(500) DEFAULT NULL COMMENT 'url',
  `images` varchar(2000) DEFAULT NULL COMMENT '线路图册(多图，OSS id 用逗号分隔)',
  `notes` text COMMENT '备注',
  `latest_arrival_time` time DEFAULT NULL COMMENT '最晚到达时间',
  `earliest_departure_time` time DEFAULT NULL COMMENT '最早离开时间',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态 0草稿 1上架 2下架',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '展示排序，数值越小越靠前',
  `version` int NOT NULL DEFAULT '0' COMMENT '版本号(乐观锁)',
  `seo_title` varchar(200) DEFAULT NULL COMMENT 'SEO标题',
  `seo_description` varchar(500) DEFAULT NULL COMMENT 'SEO描述',
  `seo_keywords` varchar(300) DEFAULT NULL COMMENT 'SEO关键词',
  `deleted_at` datetime DEFAULT NULL COMMENT '删除时间',
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_status` (`status`),
  KEY `idx_deleted` (`deleted_at`),
  KEY `idx_status_sort_order` (`status`,`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路表';

-- ----------------------------
-- holidays_tour_destination
-- Reconstructed from HolidaysTourDestination.java -- NOT exported directly
-- from production. Verify against the real table when convenient.
-- ----------------------------
CREATE TABLE `holidays_tour_destination` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tour_id` bigint NOT NULL COMMENT '线路ID',
  `destination_id` bigint NOT NULL COMMENT '目的地ID',
  `sequence` int NOT NULL DEFAULT '0' COMMENT '展示顺序，数值越小越靠前',
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `create_time` datetime DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tour_destination` (`tour_id`,`destination_id`),
  KEY `idx_tour_id` (`tour_id`),
  KEY `idx_destination_id` (`destination_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路目的地关联表';

-- ----------------------------
-- holidays_tour_itinerary
-- ----------------------------
CREATE TABLE `holidays_tour_itinerary` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `tour_id` bigint NOT NULL COMMENT '线路ID',
  `day_number` int NOT NULL COMMENT '第几天',
  `title` varchar(200) NOT NULL COMMENT '标题',
  `description` text COMMENT '描述',
  `from_destination_id` int DEFAULT NULL COMMENT '起始destinationId',
  `to_destination_id` int DEFAULT NULL COMMENT '结束destinationId',
  `meals` varchar(50) DEFAULT NULL COMMENT '餐食 B/L/D',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_tour_day` (`tour_id`,`day_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='行程表';

-- ----------------------------
-- holidays_tour_itinerary_activity
-- ----------------------------
CREATE TABLE `holidays_tour_itinerary_activity` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `itinerary_id` bigint NOT NULL COMMENT '行程ID',
  `tour_id` bigint NOT NULL COMMENT '线路ID',
  `title` varchar(200) NOT NULL COMMENT '标题',
  `description` varchar(4096) NOT NULL COMMENT '描述',
  `activity_icon` text COMMENT '活动图标',
  `subtitle` text COMMENT '副标签列表, JSON列表',
  `sort_order` int NOT NULL DEFAULT '0',
  `show_in_preview` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否在预览时展示：0不展示，1展示',
  `is_optional` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否自费活动',
  `optional_price_note` varchar(100) DEFAULT NULL COMMENT '自费活动参考价格，例如 "about 30 USD"',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_itinerary` (`itinerary_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='行程活动表';

-- ----------------------------
-- holidays_tour_itinerary_geo_backup
-- ----------------------------
CREATE TABLE `holidays_tour_itinerary_geo_backup` (
  `id` bigint NOT NULL,
  `from_destination_id` int DEFAULT NULL,
  `to_destination_id` int DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Itinerary From/To before the 2026-12 geography migration';

-- ----------------------------
-- holidays_tour_search
-- ----------------------------
CREATE TABLE `holidays_tour_search` (
  `tour_id` bigint NOT NULL COMMENT 'Tour id',
  `code` varchar(100) DEFAULT NULL COMMENT 'Tour code',
  `name` varchar(255) DEFAULT NULL COMMENT 'Tour name',
  `search_text` text COMMENT 'Search text: code, name, destination names',
  `status` bigint DEFAULT NULL COMMENT 'Tour status',
  `updated_at` datetime DEFAULT NULL COMMENT 'Sync time',
  UNIQUE KEY `uk_holidays_tour_search_tour` (`tour_id`),
  KEY `idx_holidays_tour_search_status` (`status`),
  KEY `idx_holidays_tour_search_code` (`code`),
  KEY `idx_holidays_tour_search_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='H5 tour search read model';

-- ----------------------------
-- holidays_tour_service_item
-- ----------------------------
CREATE TABLE `holidays_tour_service_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'ID',
  `tour_id` bigint NOT NULL COMMENT '线路ID',
  `item_type` tinyint NOT NULL COMMENT '项目类型 1=包含项 2=不包含项',
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '内容',
  `sort_order` int NOT NULL DEFAULT '1' COMMENT '排序',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `create_dept` bigint DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路服务项表';

-- ----------------------------
-- holidays_tour_service_item2
-- ----------------------------
CREATE TABLE `holidays_tour_service_item2` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'ID',
  `tour_id` bigint NOT NULL COMMENT '线路ID',
  `item_type` tinyint NOT NULL COMMENT '项目类型 1=包含项 2=不包含项',
  `content` varchar(500) NOT NULL COMMENT '内容',
  `sort_order` int NOT NULL DEFAULT '1' COMMENT '排序',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `create_dept` bigint DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路服务项表';

-- ----------------------------
-- holidays_tour_tag_rel
-- ----------------------------
CREATE TABLE `holidays_tour_tag_rel` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tour_id` bigint NOT NULL COMMENT '线路ID',
  `dict_code` varchar(100) NOT NULL COMMENT 'sys_dict_data.dict_value',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `create_dept` bigint DEFAULT NULL,
  `create_by` bigint DEFAULT NULL,
  `update_by` bigint DEFAULT NULL,
  `update_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tour_dict_code` (`tour_id`,`dict_code`),
  KEY `idx_tour_id` (`tour_id`),
  KEY `idx_dict_code` (`dict_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='线路标签关联表';
