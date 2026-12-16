-- ----------------------------------------------------------------------------
-- Destination geography, step 3 of 3: RE-POINT CHECKS (read only, changes nothing)
-- Run after 02_destination_data.sql. Every query should return 0 rows unless noted.
-- ----------------------------------------------------------------------------
SET NAMES utf8mb4;

-- 1. Rows the migration wanted to hide but kept shown because something still points at them.
--    For each one: re-point the itinerary day / tag to the row named in "keep_instead", then re-run 02.
SELECT d.`id`, d.`name_en`, p.`name_en` AS country,
       (SELECT COUNT(*) FROM `holidays_tour_itinerary` i WHERE i.`from_destination_id` = d.`id` OR i.`to_destination_id` = d.`id`) AS itinerary_days,
       (SELECT GROUP_CONCAT(DISTINCT t.`code`) FROM `holidays_tour_itinerary` i JOIN `holidays_tour` t ON t.`id` = i.`tour_id`
         WHERE i.`from_destination_id` = d.`id` OR i.`to_destination_id` = d.`id`) AS tours,
       (SELECT COUNT(*) FROM `holidays_destination_page_content` c WHERE c.`destination_id` = d.`id`) AS page_content,
       (SELECT COUNT(*) FROM `holidays_destination_tag_rel` r WHERE r.`destination_id` = d.`id`) AS tags
FROM `holidays_destination` d
LEFT JOIN `holidays_destination` p ON p.`id` = d.`parent_id`
WHERE d.`status` = 1 AND d.`level` = 3
  AND d.`id` IN (SELECT `id` FROM `holidays_destination_geo_hide_list`);

-- 2. Itinerary days that point at a hidden or missing destination (their tour drops out of the
--    country filter and the "N tours" count). Expected: 0 rows.
SELECT i.`id` AS itinerary_id, t.`code`, i.`day_number`, i.`from_destination_id`, i.`to_destination_id`
FROM `holidays_tour_itinerary` i JOIN `holidays_tour` t ON t.`id` = i.`tour_id`
WHERE t.`deleted_at` IS NULL AND (
      (i.`from_destination_id` IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `holidays_destination` d WHERE d.`id` = i.`from_destination_id` AND d.`status` = 1 AND d.`deleted_at` IS NULL))
   OR (i.`to_destination_id`   IS NOT NULL AND NOT EXISTS (SELECT 1 FROM `holidays_destination` d WHERE d.`id` = i.`to_destination_id`   AND d.`status` = 1 AND d.`deleted_at` IS NULL)));

-- 3. Popular / Featured entries on hidden rows (they are no longer shown). Note: a Hong Kong /
--    Macau / Taiwan tag stays here when China already had the same tag. Review, then remove in admin.
SELECT r.`id`, r.`dict_value`, d.`id` AS destination_id, d.`name_en`
FROM `holidays_destination_tag_rel` r JOIN `holidays_destination` d ON d.`id` = r.`destination_id`
WHERE d.`status` = 0;

-- 4. Country page content on hidden rows (Hong Kong / Macau / Taiwan): no longer shown on the website.
--    Copy any text worth keeping into China's page content by hand.
SELECT c.`id`, c.`status`, d.`id` AS destination_id, d.`name_en`
FROM `holidays_destination_page_content` c JOIN `holidays_destination` d ON d.`id` = c.`destination_id`
WHERE d.`status` = 0;

-- 5. Cities / areas whose "In province" is hidden, in another country, or itself a city. Expected: 0 rows.
SELECT d.`id`, d.`name_en`, d.`admin_parent_id`, a.`name_en` AS in_province, a.`status`, a.`parent_id`, d.`parent_id`
FROM `holidays_destination` d JOIN `holidays_destination` a ON a.`id` = d.`admin_parent_id`
WHERE d.`status` = 1 AND (a.`status` <> 1 OR a.`parent_id` <> d.`parent_id` OR a.`place_type` IN ('City', 'Area'));

-- 6. "N tours" per country, the same rule the website uses (active tours whose itinerary days point at
--    the country or any shown place inside it). Compare with the list in the PR description.
SELECT c.`id`, c.`name_en` AS country, k.`name_en` AS continent, COUNT(DISTINCT i.`tour_id`) AS tours
FROM `holidays_destination` c
JOIN `holidays_destination` k ON k.`id` = c.`parent_id`
JOIN `holidays_tour_itinerary` i ON i.`from_destination_id` IN (SELECT x.`id` FROM `holidays_destination` x WHERE (x.`id` = c.`id` OR (x.`parent_id` = c.`id` AND x.`status` = 1)) AND x.`deleted_at` IS NULL)
                                 OR i.`to_destination_id`   IN (SELECT x.`id` FROM `holidays_destination` x WHERE (x.`id` = c.`id` OR (x.`parent_id` = c.`id` AND x.`status` = 1)) AND x.`deleted_at` IS NULL)
JOIN `holidays_tour` t ON t.`id` = i.`tour_id` AND t.`status` = 1 AND t.`deleted_at` IS NULL
WHERE c.`level` = 2 AND c.`status` = 1
GROUP BY c.`id`, c.`name_en`, k.`name_en`
ORDER BY c.`name_en`;

-- 7. After this, rebuild the website search text once (POST /boxhilltravel_manager/tour/search/rebuild,
--    or re-save each tour), then check /tours?q=Hanoi and /tours?q=Nha%20Trang on the website.
