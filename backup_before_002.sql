-- MySQL dump 10.13  Distrib 8.4.13, for Win64 (x86_64)
--
-- Host: localhost    Database: campus_event_registration
-- ------------------------------------------------------
-- Server version	8.4.13

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Current Database: `campus_event_registration`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `campus_event_registration` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `campus_event_registration`;

--
-- Table structure for table `attendance`
--

DROP TABLE IF EXISTS `attendance`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `attendance` (
  `attendance_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `registration_id` bigint unsigned NOT NULL,
  `attendance_status` enum('PRESENT','ABSENT') NOT NULL,
  `recorded_by` bigint unsigned NOT NULL,
  `marked_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`attendance_id`),
  UNIQUE KEY `uq_attendance_registration` (`registration_id`),
  KEY `fk_attendance_organizer` (`recorded_by`),
  CONSTRAINT `fk_attendance_organizer` FOREIGN KEY (`recorded_by`) REFERENCES `users` (`user_id`),
  CONSTRAINT `fk_attendance_registration` FOREIGN KEY (`registration_id`) REFERENCES `registrations` (`registration_id`)
) ENGINE=InnoDB AUTO_INCREMENT=15 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `attendance`
--

LOCK TABLES `attendance` WRITE;
/*!40000 ALTER TABLE `attendance` DISABLE KEYS */;
/*!40000 ALTER TABLE `attendance` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `campus_locations`
--

DROP TABLE IF EXISTS `campus_locations`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `campus_locations` (
  `location_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `parent_location_id` bigint unsigned DEFAULT NULL,
  `location_name` varchar(120) NOT NULL,
  `location_type` enum('BUILDING','FLOOR','ROOM','ROOFTOP','AREA') NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`location_id`),
  UNIQUE KEY `uq_parent_location_name` (`parent_location_id`,`location_name`),
  CONSTRAINT `fk_location_parent` FOREIGN KEY (`parent_location_id`) REFERENCES `campus_locations` (`location_id`)
) ENGINE=InnoDB AUTO_INCREMENT=24 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `campus_locations`
--

LOCK TABLES `campus_locations` WRITE;
/*!40000 ALTER TABLE `campus_locations` DISABLE KEYS */;
INSERT INTO `campus_locations` VALUES (1,NULL,'Admin Building','BUILDING',NULL,1,'2026-11-29 10:22:43'),(2,1,'Floor 1','FLOOR',NULL,1,'2026-11-29 10:22:43'),(3,1,'Floor 2','FLOOR',NULL,1,'2026-11-29 10:22:43'),(4,1,'Floor 3','FLOOR',NULL,1,'2026-11-29 10:22:43'),(5,1,'Floor 4','FLOOR',NULL,1,'2026-11-29 10:22:43'),(6,1,'Rooftop','ROOFTOP',NULL,1,'2026-11-29 10:22:43'),(7,NULL,'Lecture Hall Building','BUILDING',NULL,1,'2026-11-29 10:22:43'),(8,7,'Lecture Hall 1','ROOM',NULL,1,'2026-11-29 10:22:43'),(9,7,'Lecture Hall 2','ROOM',NULL,1,'2026-11-29 10:22:43'),(10,7,'Rooftop','ROOFTOP',NULL,1,'2026-11-29 10:22:43');
/*!40000 ALTER TABLE `campus_locations` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `event_locations`
--

DROP TABLE IF EXISTS `event_locations`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `event_locations` (
  `event_id` bigint unsigned NOT NULL,
  `location_id` bigint unsigned NOT NULL,
  PRIMARY KEY (`event_id`,`location_id`),
  KEY `fk_event_location_place` (`location_id`),
  CONSTRAINT `fk_event_location_event` FOREIGN KEY (`event_id`) REFERENCES `events` (`event_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_event_location_place` FOREIGN KEY (`location_id`) REFERENCES `campus_locations` (`location_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `event_locations`
--

LOCK TABLES `event_locations` WRITE;
/*!40000 ALTER TABLE `event_locations` DISABLE KEYS */;
INSERT INTO `event_locations` VALUES (2,8);
/*!40000 ALTER TABLE `event_locations` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `events`
--

DROP TABLE IF EXISTS `events`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `events` (
  `event_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `organizer_id` bigint unsigned NOT NULL,
  `title` varchar(150) NOT NULL,
  `description` text,
  `category` varchar(80) DEFAULT NULL,
  `venue` varchar(150) DEFAULT NULL,
  `start_datetime` datetime NOT NULL,
  `end_datetime` datetime NOT NULL,
  `registration_deadline` datetime NOT NULL,
  `capacity` int unsigned NOT NULL,
  `event_status` enum('DRAFT','PUBLISHED','CANCELLED','COMPLETED') NOT NULL DEFAULT 'DRAFT',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`event_id`),
  KEY `fk_event_organizer` (`organizer_id`),
  CONSTRAINT `fk_event_organizer` FOREIGN KEY (`organizer_id`) REFERENCES `users` (`user_id`),
  CONSTRAINT `chk_event_capacity` CHECK ((`capacity` >= 1)),
  CONSTRAINT `chk_event_dates` CHECK ((`end_datetime` > `start_datetime`)),
  CONSTRAINT `chk_registration_deadline` CHECK ((`registration_deadline` <= `start_datetime`))
) ENGINE=InnoDB AUTO_INCREMENT=75 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `events`
--

LOCK TABLES `events` WRITE;
/*!40000 ALTER TABLE `events` DISABLE KEYS */;
INSERT INTO `events` VALUES (2,2,'AI Seminar','AI seminar for first year students at SIT','Academic','Lecture Hall Building - Lecture Hall 1','2026-12-20 07:00:00','2026-12-20 09:00:00','2026-12-19 03:00:00',300,'PUBLISHED','2026-12-18 06:48:24','2026-12-18 06:48:24');
/*!40000 ALTER TABLE `events` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `guests`
--

DROP TABLE IF EXISTS `guests`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `guests` (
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
) ENGINE=InnoDB AUTO_INCREMENT=19 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `guests`
--

LOCK TABLES `guests` WRITE;
/*!40000 ALTER TABLE `guests` DISABLE KEYS */;
/*!40000 ALTER TABLE `guests` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `registrations`
--

DROP TABLE IF EXISTS `registrations`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `registrations` (
  `registration_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `user_id` bigint unsigned DEFAULT NULL,
  `event_id` bigint unsigned NOT NULL,
  `ticket_type_id` bigint unsigned NOT NULL,
  `registration_status` enum('CONFIRMED','WAITLISTED','CANCELLED') NOT NULL DEFAULT 'CONFIRMED',
  `registered_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `attendee_name` varchar(100) NOT NULL,
  `attendee_email` varchar(150) NOT NULL,
  `attendee_phone` varchar(30) DEFAULT NULL,
  `booking_reference` varchar(30) NOT NULL,
  PRIMARY KEY (`registration_id`),
  UNIQUE KEY `uq_event_attendee_email` (`event_id`,`attendee_email`),
  UNIQUE KEY `uq_booking_reference` (`booking_reference`),
  UNIQUE KEY `uq_user_event` (`user_id`,`event_id`),
  KEY `fk_registration_ticket_event` (`ticket_type_id`,`event_id`),
  CONSTRAINT `fk_registration_event` FOREIGN KEY (`event_id`) REFERENCES `events` (`event_id`),
  CONSTRAINT `fk_registration_ticket_event` FOREIGN KEY (`ticket_type_id`, `event_id`) REFERENCES `ticket_types` (`ticket_type_id`, `event_id`),
  CONSTRAINT `fk_registration_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=54 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `registrations`
--

LOCK TABLES `registrations` WRITE;
/*!40000 ALTER TABLE `registrations` DISABLE KEYS */;
/*!40000 ALTER TABLE `registrations` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ticket_types`
--

DROP TABLE IF EXISTS `ticket_types`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ticket_types` (
  `ticket_type_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `event_id` bigint unsigned NOT NULL,
  `ticket_name` varchar(50) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  `price` decimal(10,2) NOT NULL DEFAULT '0.00',
  `ticket_capacity` int unsigned NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`ticket_type_id`),
  UNIQUE KEY `uq_event_ticket` (`event_id`,`ticket_name`),
  UNIQUE KEY `uq_ticket_type_event` (`ticket_type_id`,`event_id`),
  CONSTRAINT `fk_ticket_event` FOREIGN KEY (`event_id`) REFERENCES `events` (`event_id`),
  CONSTRAINT `chk_ticket_capacity` CHECK ((`ticket_capacity` >= 1)),
  CONSTRAINT `chk_ticket_price` CHECK ((`price` >= 0))
) ENGINE=InnoDB AUTO_INCREMENT=39 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ticket_types`
--

LOCK TABLES `ticket_types` WRITE;
/*!40000 ALTER TABLE `ticket_types` DISABLE KEYS */;
/*!40000 ALTER TABLE `ticket_types` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `user_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `full_name` varchar(100) NOT NULL,
  `email` varchar(150) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `role` enum('USER','ADMIN') NOT NULL,
  `institutional_id` varchar(50) DEFAULT NULL,
  `department` varchar(100) DEFAULT NULL,
  `account_status` enum('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `admin_account_slot` tinyint GENERATED ALWAYS AS ((case when (`role` = _utf8mb4'ADMIN') then 1 else NULL end)) STORED,
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `email` (`email`),
  UNIQUE KEY `institutional_id` (`institutional_id`),
  UNIQUE KEY `uq_single_admin` (`admin_account_slot`)
) ENGINE=InnoDB AUTO_INCREMENT=68 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` (`user_id`, `full_name`, `email`, `password_hash`, `role`, `institutional_id`, `department`, `account_status`, `created_at`) VALUES (1,'Aman Birhanu','amanuel@gmail.com','PBKDF2$210000$idYGBI/Gq3CJRZeenfoqOA==$vgFMFIrOvcS3atkdqx4On08XC083aZOHabLTBySgXXo=','USER',NULL,NULL,'ACTIVE','2026-11-29 08:29:13'),(2,'Admin','bijisterbosch@gmail.com','PBKDF2$210000$HB0IQ48N3ZgzuVQ6AC8MKw==$JNkCT9+YKtmimJPdc2cKjZuNLJ2KkgbbRbjrqYQOVJM=','ADMIN',NULL,NULL,'ACTIVE','2026-11-29 08:49:46'),(6,'Mekdes Haile','mekdes@gmail.com','PBKDF2$210000$OzXTBPOQ6lK1ywfTduNfOA==$o7MUBJawIvC08jCNZ1SOCxXEqRyFt12fRKSFVWtnVfg=','USER',NULL,NULL,'ACTIVE','2026-12-18 06:43:29');
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-23 11:24:14
