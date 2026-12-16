-- ----------------------------------------------------------------------------
-- Destination geography, step 1 of 3: schema (holidays_destination)
--
--   place_type      type of a level-3 place: Province, State, Prefecture, Region, County,
--                   Municipality, Autonomous region, SAR, Governorate, City, Area, ...
--   admin_parent_id the "In province" link: a City or Area points at the level-3 province /
--                   state / region it lies in. parent_id stays the COUNTRY, so the website
--                   filter, counts, search and wishlist keep working unchanged.
--   slug            optional fixed web-address part (not used by the website yet)
--
-- Run AFTER the backend that knows these columns is deployed (the old backend ignores them,
-- so running it before is also safe). Safe to run twice: each change checks first.
-- Rollback: 01_destination_schema_rollback.sql
-- ----------------------------------------------------------------------------

DROP PROCEDURE IF EXISTS `geo_add_column_if_missing`;
DELIMITER $$
CREATE PROCEDURE `geo_add_column_if_missing`(IN p_column VARCHAR(64), IN p_ddl TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holidays_destination'
                     AND COLUMN_NAME = p_column) THEN
        SET @geo_sql = p_ddl;
        PREPARE geo_stmt FROM @geo_sql;
        EXECUTE geo_stmt;
        DEALLOCATE PREPARE geo_stmt;
    END IF;
END$$
DELIMITER ;

DROP PROCEDURE IF EXISTS `geo_add_index_if_missing`;
DELIMITER $$
CREATE PROCEDURE `geo_add_index_if_missing`(IN p_index VARCHAR(64), IN p_ddl TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holidays_destination'
                     AND INDEX_NAME = p_index) THEN
        SET @geo_sql = p_ddl;
        PREPARE geo_stmt FROM @geo_sql;
        EXECUTE geo_stmt;
        DEALLOCATE PREPARE geo_stmt;
    END IF;
END$$
DELIMITER ;

CALL geo_add_column_if_missing('place_type',
    'ALTER TABLE `holidays_destination` ADD COLUMN `place_type` varchar(32) NULL DEFAULT NULL COMMENT ''Level-3 place type: Province, State, Region, City, Area...'' AFTER `level`');
CALL geo_add_column_if_missing('admin_parent_id',
    'ALTER TABLE `holidays_destination` ADD COLUMN `admin_parent_id` bigint NULL DEFAULT NULL COMMENT ''In province: level-3 province/state/region a City or Area lies in'' AFTER `place_type`');
CALL geo_add_column_if_missing('slug',
    'ALTER TABLE `holidays_destination` ADD COLUMN `slug` varchar(128) NULL DEFAULT NULL COMMENT ''Optional fixed web-address part'' AFTER `admin_parent_id`');

CALL geo_add_index_if_missing('idx_destination_parent_status',
    'ALTER TABLE `holidays_destination` ADD KEY `idx_destination_parent_status` (`parent_id`, `status`)');
CALL geo_add_index_if_missing('idx_destination_admin_parent',
    'ALTER TABLE `holidays_destination` ADD KEY `idx_destination_admin_parent` (`admin_parent_id`)');
CALL geo_add_index_if_missing('idx_destination_name_en',
    'ALTER TABLE `holidays_destination` ADD KEY `idx_destination_name_en` (`name_en`(64))');

DROP PROCEDURE IF EXISTS `geo_add_column_if_missing`;
DROP PROCEDURE IF EXISTS `geo_add_index_if_missing`;

-- Check: should list place_type, admin_parent_id, slug
SELECT COLUMN_NAME, COLUMN_TYPE FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holidays_destination'
  AND COLUMN_NAME IN ('place_type', 'admin_parent_id', 'slug');
