-- Additive migration for existing FoodManagement databases.
-- Run once against the intended database; it does not alter existing image_path values.
-- Set the active database before running this file, or replace the next line with the target schema.
USE food_management;

SET @column_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'categories' AND COLUMN_NAME = 'image_path'
);
SET @sql := IF(@column_exists = 0,
    'ALTER TABLE categories ADD COLUMN image_path VARCHAR(500) NULL AFTER description',
    'SELECT 1');
PREPARE migration_statement FROM @sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;
