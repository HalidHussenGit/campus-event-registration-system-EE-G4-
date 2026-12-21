-- Non-destructive, idempotent migration for campus_event_registration
-- Safe to run against a populated database (no DROP statements, no data deletion).

USE `campus_event_registration`;

-- 1. Ensure campus_locations exists (supports campus -> building -> floor/room/lab/hall/rooftop/area)
CREATE TABLE IF NOT EXISTS `campus_locations` (
  `location_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `parent_location_id` bigint unsigned DEFAULT NULL,
  `location_name` varchar(120) NOT NULL,
  `location_type` enum('CAMPUS','BUILDING','FLOOR','ROOM','LAB','HALL','ROOFTOP','AREA') NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`location_id`),
  UNIQUE KEY `uq_parent_location_name` (`parent_location_id`,`location_name`),
  CONSTRAINT `fk_location_parent` FOREIGN KEY (`parent_location_id`) REFERENCES `campus_locations` (`location_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Non-destructively expand location_type enum to include CAMPUS, LAB, HALL alongside existing values
ALTER TABLE `campus_locations`
  MODIFY COLUMN `location_type` enum('CAMPUS','BUILDING','FLOOR','ROOM','LAB','HALL','ROOFTOP','AREA') NOT NULL;

-- 2. Ensure event_locations exists
CREATE TABLE IF NOT EXISTS `event_locations` (
  `event_id` bigint unsigned NOT NULL,
  `location_id` bigint unsigned NOT NULL,
  PRIMARY KEY (`event_id`,`location_id`),
  KEY `fk_event_location_place` (`location_id`),
  CONSTRAINT `fk_event_location_event` FOREIGN KEY (`event_id`) REFERENCES `events` (`event_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_event_location_place` FOREIGN KEY (`location_id`) REFERENCES `campus_locations` (`location_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 3. Ensure guests table exists (separate from student registrations/attendance)
CREATE TABLE IF NOT EXISTS `guests` (
  `guest_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `event_id` bigint unsigned NOT NULL,
  `full_name` varchar(100) NOT NULL,
  `email` varchar(150) DEFAULT NULL,
  `phone_number` varchar(30) DEFAULT NULL,
  `organization` varchar(150) DEFAULT NULL,
  `guest_type` enum('SPEAKER','VIP','SPONSOR','OFFICIAL','OTHER') NOT NULL DEFAULT 'OTHER',
  `invitation_status` enum('INVITED','CONFIRMED','DECLINED') NOT NULL DEFAULT 'INVITED',
  `attendance_status` enum('NOT_MARKED','PRESENT','ABSENT') NOT NULL DEFAULT 'NOT_MARKED',
  `invited_by` bigint unsigned NOT NULL,
  `invited_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`guest_id`),
  UNIQUE KEY `uq_event_guest_email` (`event_id`,`email`),
  KEY `fk_guest_inviter` (`invited_by`),
  CONSTRAINT `fk_guest_event` FOREIGN KEY (`event_id`) REFERENCES `events` (`event_id`),
  CONSTRAINT `fk_guest_inviter` FOREIGN KEY (`invited_by`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 4. Ensure composite unique index on ticket_types (ticket_type_id, event_id) exists
SET @uq_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'ticket_types'
    AND INDEX_NAME = 'uq_ticket_type_event'
);
SET @sql_uq := IF(@uq_exists = 0,
  'ALTER TABLE `ticket_types` ADD UNIQUE KEY `uq_ticket_type_event` (`ticket_type_id`,`event_id`)',
  'SELECT 1');
PREPARE stmt_uq FROM @sql_uq;
EXECUTE stmt_uq;
DEALLOCATE PREPARE stmt_uq;

-- 5. Ensure composite FK on registrations (ticket_type_id, event_id) -> ticket_types (ticket_type_id, event_id) exists
SET @fk_exists := (
  SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE CONSTRAINT_SCHEMA = DATABASE()
    AND TABLE_NAME = 'registrations'
    AND CONSTRAINT_NAME = 'fk_registration_ticket_event'
    AND CONSTRAINT_TYPE = 'FOREIGN KEY'
);
SET @sql_fk := IF(@fk_exists = 0,
  'ALTER TABLE `registrations` ADD CONSTRAINT `fk_registration_ticket_event` FOREIGN KEY (`ticket_type_id`, `event_id`) REFERENCES `ticket_types` (`ticket_type_id`, `event_id`)',
  'SELECT 1');
PREPARE stmt_fk FROM @sql_fk;
EXECUTE stmt_fk;
DEALLOCATE PREPARE stmt_fk;
