-- ----------------------------------------------------------------------------
-- Rollback of 01_destination_schema.sql. Run only AFTER 02_destination_data_rollback.sql
-- and only with a backend that does not use these columns (the new backend needs them).
-- Safe to run twice.
-- ----------------------------------------------------------------------------

DROP PROCEDURE IF EXISTS `geo_drop_if_present`;
DELIMITER $$
CREATE PROCEDURE `geo_drop_if_present`(IN p_kind VARCHAR(8), IN p_name VARCHAR(64))
BEGIN
    IF p_kind = 'index' AND EXISTS (SELECT 1 FROM information_schema.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holidays_destination' AND INDEX_NAME = p_name) THEN
        SET @geo_sql = CONCAT('ALTER TABLE `holidays_destination` DROP INDEX `', p_name, '`');
        PREPARE geo_stmt FROM @geo_sql; EXECUTE geo_stmt; DEALLOCATE PREPARE geo_stmt;
    END IF;
    IF p_kind = 'column' AND EXISTS (SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'holidays_destination' AND COLUMN_NAME = p_name) THEN
        SET @geo_sql = CONCAT('ALTER TABLE `holidays_destination` DROP COLUMN `', p_name, '`');
        PREPARE geo_stmt FROM @geo_sql; EXECUTE geo_stmt; DEALLOCATE PREPARE geo_stmt;
    END IF;
END$$
DELIMITER ;

CALL geo_drop_if_present('index', 'idx_destination_parent_status');
CALL geo_drop_if_present('index', 'idx_destination_admin_parent');
CALL geo_drop_if_present('index', 'idx_destination_name_en');
CALL geo_drop_if_present('column', 'slug');
CALL geo_drop_if_present('column', 'admin_parent_id');
CALL geo_drop_if_present('column', 'place_type');

DROP PROCEDURE IF EXISTS `geo_drop_if_present`;
