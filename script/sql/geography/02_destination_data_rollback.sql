-- ----------------------------------------------------------------------------
-- Rollback of 02_destination_data.sql: puts names, types, parents, status, itinerary From/To and
-- Popular/Featured links back as they were before the first run. City/Area rows the migration added
-- are deleted only when nothing points at them; otherwise they are hidden and listed.
-- Safe to run more than once. The backup tables are kept (drop them by hand when no longer needed).
-- ----------------------------------------------------------------------------
SET NAMES utf8mb4;
START TRANSACTION;

UPDATE `holidays_tour_itinerary` i JOIN `holidays_tour_itinerary_geo_backup` b ON b.`id` = i.`id`
SET i.`from_destination_id` = b.`from_destination_id`, i.`to_destination_id` = b.`to_destination_id`;

UPDATE `holidays_destination_tag_rel` t JOIN `holidays_destination_tag_rel_geo_backup` b ON b.`id` = t.`id`
SET t.`destination_id` = b.`destination_id`;

UPDATE `holidays_destination` d JOIN `holidays_destination_geo_backup` b ON b.`id` = d.`id`
SET d.`name` = b.`name`, d.`name_en` = b.`name_en`, d.`parent_id` = b.`parent_id`, d.`status` = b.`status`,
    d.`place_type` = b.`place_type`, d.`admin_parent_id` = b.`admin_parent_id`;

-- Added rows still used by an itinerary day (e.g. re-pointed after the migration): hide and list them
SELECT d.`id`, d.`name_en`, 'added row still used - hidden, not deleted' AS note FROM `holidays_destination` d
JOIN `holidays_destination_geo_added` a ON a.`id` = d.`id`
WHERE EXISTS (SELECT 1 FROM `holidays_tour_itinerary` i WHERE i.`from_destination_id` = d.`id` OR i.`to_destination_id` = d.`id`);
UPDATE `holidays_destination` d JOIN `holidays_destination_geo_added` a ON a.`id` = d.`id` SET d.`status` = 0;
DELETE d FROM `holidays_destination` d JOIN `holidays_destination_geo_added` a ON a.`id` = d.`id`
WHERE NOT EXISTS (SELECT 1 FROM `holidays_tour_itinerary` i WHERE i.`from_destination_id` = d.`id` OR i.`to_destination_id` = d.`id`)
  AND NOT EXISTS (SELECT 1 FROM `holidays_destination_tag_rel` t WHERE t.`destination_id` = d.`id`)
  AND NOT EXISTS (SELECT 1 FROM `holidays_destination_page_content` p WHERE p.`destination_id` = d.`id`);
DELETE a FROM `holidays_destination_geo_added` a WHERE NOT EXISTS (SELECT 1 FROM `holidays_destination` d WHERE d.`id` = a.`id`);

COMMIT;
