-- ----------------------------------------------------------------------------
-- 线路视频 holidays_tour.video_url
-- 一个 YouTube/Vimeo/mp4 链接，作为线路图册的第一张媒体展示。
-- 只需执行一次。
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_tour`
    ADD COLUMN `video_url` varchar(500) NULL COMMENT '视频URL(YouTube/Vimeo/mp4)' AFTER `map_image`;
