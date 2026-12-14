-- #78: store customer messaging app + preferred contact method across account profile, checkout
-- and the contact-us form. Shared values: messagingApp (WHATSAPP/WECHAT/TELEGRAM/LINE/VIBER/OTHER),
-- preferredContactMethod (EMAIL/PHONE/WHATSAPP/WECHAT/OTHER_APP), bestContactTime
-- (ANY/MORNING/AFTERNOON/EVENING).

-- 1. Account profile (My account > Personal details)
ALTER TABLE customer_contact_info
    ADD messaging_app varchar(20) NULL COMMENT 'Messaging app: WHATSAPP/WECHAT/TELEGRAM/LINE/VIBER/OTHER',
    ADD messaging_app_name varchar(30) NULL COMMENT 'Messaging app name when messaging_app = OTHER',
    ADD messaging_id varchar(60) NULL COMMENT 'Messaging ID or number',
    ADD preferred_contact_method varchar(20) NOT NULL DEFAULT 'EMAIL' COMMENT 'EMAIL/PHONE/WHATSAPP/WECHAT/OTHER_APP',
    ADD best_contact_time varchar(20) NULL COMMENT 'ANY/MORNING/AFTERNOON/EVENING, customer local time';

-- 2. Booking / checkout (lead traveller contact)
ALTER TABLE holidays_order
    ADD contact_messaging_app varchar(20) NULL COMMENT 'Messaging app: WHATSAPP/WECHAT/TELEGRAM/LINE/VIBER/OTHER',
    ADD contact_messaging_app_name varchar(30) NULL COMMENT 'Messaging app name when contact_messaging_app = OTHER',
    ADD contact_messaging_id varchar(60) NULL COMMENT 'Messaging ID or number',
    ADD contact_preferred_method varchar(20) NOT NULL DEFAULT 'EMAIL' COMMENT 'EMAIL/PHONE/WHATSAPP/WECHAT/OTHER_APP',
    ADD contact_best_time varchar(20) NULL COMMENT 'ANY/MORNING/AFTERNOON/EVENING, customer local time';

-- 3. Contact Us / Free quote (structured, optional upgrade over the message-text fields)
ALTER TABLE holidays_customer_contact_us
    ADD messaging_app varchar(20) NULL COMMENT 'Messaging app: WHATSAPP/WECHAT/TELEGRAM/LINE/VIBER/OTHER',
    ADD messaging_app_name varchar(30) NULL COMMENT 'Messaging app name when messaging_app = OTHER',
    ADD messaging_id varchar(60) NULL COMMENT 'Messaging ID or number',
    ADD preferred_contact_method varchar(20) NULL COMMENT 'EMAIL/PHONE/WHATSAPP/WECHAT/OTHER_APP',
    ADD best_contact_time varchar(20) NULL COMMENT 'ANY/MORNING/AFTERNOON/EVENING, customer local time';
