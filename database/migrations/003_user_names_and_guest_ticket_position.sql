-- Non-destructive, idempotent MySQL 8.4 migration for:
--   1. Separate users.first_name and users.last_name (retaining full_name)
--   2. Dedicated guests.position and event-scoped guests.ticket_type_id
-- Safe to execute on populated databases; rerunnable without overwriting data.

USE `campus_event_registration`;

-- 1. Add users.first_name if missing
SET @col_first_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'users'
    AND COLUMN_NAME = 'first_name'
);
SET @sql_add_first := IF(
  @col_first_exists = 0,
  'ALTER TABLE `users` ADD COLUMN `first_name` varchar(100) NULL AFTER `full_name`',
  'SELECT 1'
);
PREPARE stmt FROM @sql_add_first;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2. Add users.last_name if missing
SET @col_last_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'users'
    AND COLUMN_NAME = 'last_name'
);
SET @sql_add_last := IF(
  @col_last_exists = 0,
  'ALTER TABLE `users` ADD COLUMN `last_name` varchar(100) NULL AFTER `first_name`',
  'SELECT 1'
);
PREPARE stmt FROM @sql_add_last;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 3. Safely backfill first_name & last_name only where both are currently NULL
--    Multi-word full_name: first token -> first_name, remaining tokens -> last_name.
--    Single-word full_name (e.g. 'Admin'): first token -> first_name, last_name stays NULL.
--    Original full_name is preserved untouched.
UPDATE `users`
SET
  `first_name` = CASE
    WHEN TRIM(`full_name`) = '' THEN NULL
    WHEN LOCATE(' ', TRIM(`full_name`)) > 0 THEN SUBSTRING_INDEX(TRIM(`full_name`), ' ', 1)
    ELSE TRIM(`full_name`)
  END,
  `last_name` = CASE
    WHEN LOCATE(' ', TRIM(`full_name`)) > 0
      THEN NULLIF(TRIM(SUBSTRING(TRIM(`full_name`), LOCATE(' ', TRIM(`full_name`)) + 1)), '')
    ELSE NULL
  END
WHERE `first_name` IS NULL
  AND `last_name` IS NULL;

-- 4. Index users(first_name, last_name) if missing
SET @idx_user_names := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'users'
    AND INDEX_NAME = 'idx_users_first_last_name'
);
SET @sql_idx_user_names := IF(
  @idx_user_names = 0,
  'ALTER TABLE `users` ADD KEY `idx_users_first_last_name` (`first_name`, `last_name`)',
  'SELECT 1'
);
PREPARE stmt FROM @sql_idx_user_names;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 5. Add guests.ticket_type_id (nullable, event-scoped) if missing
SET @col_guest_ticket := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'guests'
    AND COLUMN_NAME = 'ticket_type_id'
);
SET @sql_add_guest_ticket := IF(
  @col_guest_ticket = 0,
  'ALTER TABLE `guests` ADD COLUMN `ticket_type_id` bigint unsigned NULL AFTER `event_id`',
  'SELECT 1'
);
PREPARE stmt FROM @sql_add_guest_ticket;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 6. Add guests.position (nullable, supports standard or custom roles) if missing
SET @col_guest_pos := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'guests'
    AND COLUMN_NAME = 'position'
);
SET @sql_add_guest_pos := IF(
  @col_guest_pos = 0,
  'ALTER TABLE `guests` ADD COLUMN `position` varchar(100) NULL AFTER `organization`',
  'SELECT 1'
);
PREPARE stmt FROM @sql_add_guest_pos;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 7. Index guests(ticket_type_id, event_id) if missing
SET @idx_guest_ticket := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'guests'
    AND INDEX_NAME = 'idx_guest_ticket_event'
);
SET @sql_idx_guest_ticket := IF(
  @idx_guest_ticket = 0,
  'ALTER TABLE `guests` ADD KEY `idx_guest_ticket_event` (`ticket_type_id`, `event_id`)',
  'SELECT 1'
);
PREPARE stmt FROM @sql_idx_guest_ticket;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 8. Enforce event-scoped ticket integrity via composite FK to ticket_types(ticket_type_id, event_id)
SET @fk_guest_ticket := (
  SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'guests'
    AND CONSTRAINT_TYPE = 'FOREIGN KEY'
    AND CONSTRAINT_NAME = 'fk_guest_ticket_event'
);
SET @sql_fk_guest_ticket := IF(
  @fk_guest_ticket = 0,
  'ALTER TABLE `guests` ADD CONSTRAINT `fk_guest_ticket_event` FOREIGN KEY (`ticket_type_id`, `event_id`) REFERENCES `ticket_types` (`ticket_type_id`, `event_id`)',
  'SELECT 1'
);
PREPARE stmt FROM @sql_fk_guest_ticket;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
