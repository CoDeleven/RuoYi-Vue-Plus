-- ----------------------------------------------------------------------------
-- 自费活动标记 holidays_tour_itinerary_activity.is_optional / optional_price_note
-- 替代原先用一条 "Optional Activities" 占位活动充当分隔标记的做法。
-- 只需执行一次。
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_tour_itinerary_activity`
    ADD COLUMN `is_optional` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否自费活动' AFTER `show_in_preview`,
    ADD COLUMN `optional_price_note` varchar(100) NULL COMMENT '自费活动参考价格，例如 "about 30 USD"' AFTER `is_optional`;
