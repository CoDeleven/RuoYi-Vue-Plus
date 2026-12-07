-- ----------------------------------------------------------------------------
-- Room sharing / single supplement (MySQL 8)
-- Prices are per person, twin share. An order can book N single rooms, each charged
-- the tour's single supplement (holidays_tour.single_supplement). When the travellers
-- left after single rooms are odd, one traveller is a guaranteed room share.
--
-- Run ONCE, BEFORE deploying the backend that contains this change
-- (the entities map these columns, so order queries fail until they exist).
-- Existing orders get single_rooms = 0, room_share = 0, single_supplement_amount = 0,
-- which matches how they were priced.
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_order`
    ADD COLUMN `single_rooms` int NOT NULL DEFAULT 0 COMMENT 'Number of single rooms booked (0..traveler_count)' AFTER `traveler_count`,
    ADD COLUMN `room_share` tinyint(1) NOT NULL DEFAULT 0 COMMENT '1 = one traveller shares a room (guaranteed same-gender match, no extra cost)' AFTER `single_rooms`,
    ADD COLUMN `single_supplement` decimal(18, 2) NULL COMMENT 'Single supplement per single room, snapshot of holidays_tour.single_supplement' AFTER `tour_amount`,
    ADD COLUMN `single_supplement_amount` decimal(18, 2) NOT NULL DEFAULT 0 COMMENT 'single_rooms x single_supplement' AFTER `single_supplement`;

ALTER TABLE `holidays_order_traveler`
    ADD COLUMN `gender` varchar(16) NULL COMMENT 'MALE / FEMALE / OTHER; required for the room-share traveller' AFTER `title`;
