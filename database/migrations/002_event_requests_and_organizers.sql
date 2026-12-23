-- Non-destructive, idempotent migration for Event Request, Approval & Scoped Organizer System
-- Safe for a populated database (CREATE TABLE IF NOT EXISTS, idempotent seed).

USE `campus_event_registration`;

-- 1. Predefined decline reasons
CREATE TABLE IF NOT EXISTS `decline_reasons` (
  `reason_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `reason_code` varchar(50) NOT NULL,
  `reason_label` varchar(150) NOT NULL,
  `requires_custom_text` tinyint(1) NOT NULL DEFAULT '0',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`reason_id`),
  UNIQUE KEY `uq_decline_reason_code` (`reason_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO `decline_reasons` (`reason_code`, `reason_label`, `requires_custom_text`, `is_active`) VALUES
  ('INSUFFICIENT_INFO', 'Insufficient event info', 0, 1),
  ('VENUE_UNAVAILABLE', 'Venue unavailable', 0, 1),
  ('SCHEDULING_CONFLICT', 'Scheduling conflict', 0, 1),
  ('CAMPUS_REQUIREMENTS', 'Doesn''t meet campus requirements', 0, 1),
  ('DUPLICATE_REQUEST', 'Duplicate request', 0, 1),
  ('INSUFFICIENT_ORGANIZER', 'Insufficient organizer details', 0, 1),
  ('RESOURCES_UNAVAILABLE', 'Resources unavailable', 0, 1),
  ('OTHER', 'Other', 1, 1)
ON DUPLICATE KEY UPDATE
  `reason_label` = VALUES(`reason_label`),
  `requires_custom_text` = VALUES(`requires_custom_text`),
  `is_active` = VALUES(`is_active`);

-- 2. Event creation requests submitted by users/students
CREATE TABLE IF NOT EXISTS `event_requests` (
  `request_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `requester_id` bigint unsigned NOT NULL,
  `requester_name` varchar(100) NOT NULL,
  `requester_email` varchar(150) NOT NULL,
  `requester_contact` varchar(100) DEFAULT NULL,
  `title` varchar(150) NOT NULL,
  `category` varchar(80) NOT NULL,
  `description` text NOT NULL,
  `objectives` text NOT NULL,
  `event_type` varchar(80) NOT NULL,
  `target_audience` varchar(150) NOT NULL,
  `expected_participants` int unsigned NOT NULL,
  `start_datetime` datetime NOT NULL,
  `end_datetime` datetime NOT NULL,
  `location_id` bigint unsigned NOT NULL,
  `venue_type` varchar(80) DEFAULT NULL,
  `alternative_venue` varchar(150) DEFAULT NULL,
  `venue_needs` text DEFAULT NULL,
  `organizing_club` varchar(150) DEFAULT NULL,
  `extra_contact` varchar(150) DEFAULT NULL,
  `equipment_needs` text DEFAULT NULL,
  `technical_needs` text DEFAULT NULL,
  `special_arrangements` text DEFAULT NULL,
  `requires_tickets` tinyint(1) NOT NULL DEFAULT '0',
  `registration_needed` tinyint(1) NOT NULL DEFAULT '1',
  `requested_capacity` int unsigned DEFAULT NULL,
  `notes` text DEFAULT NULL,
  `request_status` enum('PENDING','APPROVED','DECLINED','REVISION_REQUESTED') NOT NULL DEFAULT 'PENDING',
  `submitted_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `reviewed_at` timestamp NULL DEFAULT NULL,
  `reviewed_by` bigint unsigned DEFAULT NULL,
  `decline_reason_id` bigint unsigned DEFAULT NULL,
  `custom_decline_reason` varchar(255) DEFAULT NULL,
  `review_comments` text DEFAULT NULL,
  `resulting_event_id` bigint unsigned DEFAULT NULL,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`request_id`),
  UNIQUE KEY `uq_request_resulting_event` (`resulting_event_id`),
  KEY `idx_event_requests_requester` (`requester_id`),
  KEY `idx_event_requests_status` (`request_status`),
  KEY `idx_event_requests_location` (`location_id`),
  KEY `idx_event_requests_submitted` (`submitted_at`),
  KEY `fk_event_request_reviewer` (`reviewed_by`),
  KEY `fk_event_request_decline_reason` (`decline_reason_id`),
  CONSTRAINT `fk_event_request_requester` FOREIGN KEY (`requester_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `fk_event_request_location` FOREIGN KEY (`location_id`) REFERENCES `campus_locations` (`location_id`),
  CONSTRAINT `fk_event_request_reviewer` FOREIGN KEY (`reviewed_by`) REFERENCES `users` (`user_id`),
  CONSTRAINT `fk_event_request_decline_reason` FOREIGN KEY (`decline_reason_id`) REFERENCES `decline_reasons` (`reason_id`),
  CONSTRAINT `fk_event_request_resulting_event` FOREIGN KEY (`resulting_event_id`) REFERENCES `events` (`event_id`),
  CONSTRAINT `chk_event_request_participants` CHECK ((`expected_participants` >= 1)),
  CONSTRAINT `chk_event_request_dates` CHECK ((`end_datetime` > `start_datetime`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 3. Event-scoped organizer assignments (prevents duplicate active assignments while preserving history)
CREATE TABLE IF NOT EXISTS `event_organizers` (
  `assignment_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `event_id` bigint unsigned NOT NULL,
  `user_id` bigint unsigned NOT NULL,
  `assigned_by` bigint unsigned NOT NULL,
  `assigned_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `revoked_at` timestamp NULL DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `active_slot` tinyint GENERATED ALWAYS AS ((case when (`is_active` = 1) then 1 else NULL end)) STORED,
  PRIMARY KEY (`assignment_id`),
  UNIQUE KEY `uq_active_event_organizer` (`event_id`, `user_id`, `active_slot`),
  KEY `idx_event_organizers_user_active` (`user_id`, `is_active`),
  KEY `idx_event_organizers_event_active` (`event_id`, `is_active`),
  KEY `fk_event_organizer_assigner` (`assigned_by`),
  CONSTRAINT `fk_event_organizer_event` FOREIGN KEY (`event_id`) REFERENCES `events` (`event_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_event_organizer_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `fk_event_organizer_assigner` FOREIGN KEY (`assigned_by`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 4. Full audit history for event requests and organizer assignments
CREATE TABLE IF NOT EXISTS `event_request_history` (
  `history_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `request_id` bigint unsigned NOT NULL,
  `actor_id` bigint unsigned NOT NULL,
  `action_type` enum('SUBMITTED','UPDATED','RESUBMITTED','REVISION_REQUESTED','APPROVED','DECLINED','ORGANIZER_ASSIGNED','ORGANIZER_REVOKED') NOT NULL,
  `comments` text DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`history_id`),
  KEY `idx_request_history_req_time` (`request_id`, `created_at`),
  KEY `fk_request_history_actor` (`actor_id`),
  CONSTRAINT `fk_request_history_request` FOREIGN KEY (`request_id`) REFERENCES `event_requests` (`request_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_request_history_actor` FOREIGN KEY (`actor_id`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
