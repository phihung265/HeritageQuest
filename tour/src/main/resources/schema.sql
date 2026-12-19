-- HeritageQuest — Tour & Quest Service (chạy tay trong SSMS, rồi data.sql)
-- DB logic heritage_tour. Không JOIN/FK chéo DB: poi_id/user_id chỉ là String ID của service khác.
IF NOT EXISTS (SELECT * FROM sys.databases WHERE name=N'heritage_tour') CREATE DATABASE heritage_tour;
GO
USE heritage_tour;
GO
IF OBJECT_ID(N'dbo.tours',N'U') IS NULL
CREATE TABLE dbo.tours(
 id VARCHAR(64) NOT NULL PRIMARY KEY, name NVARCHAR(200) NOT NULL, description NVARCHAR(2000) NULL,
 location NVARCHAR(200) NULL, status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
 cover_image_url VARCHAR(500) NULL, created_by VARCHAR(64) NULL,
 created_at DATETIMEOFFSET(6) NOT NULL, updated_at DATETIMEOFFSET(6) NOT NULL, published_at DATETIMEOFFSET(6) NULL,
 CONSTRAINT CK_tour_status CHECK(status IN ('DRAFT','PUBLISHED','ARCHIVED')));
GO
IF OBJECT_ID(N'dbo.quests',N'U') IS NULL
CREATE TABLE dbo.quests(
 id VARCHAR(64) NOT NULL PRIMARY KEY, tour_id VARCHAR(64) NOT NULL, poi_id VARCHAR(64) NULL,
 title NVARCHAR(200) NOT NULL, description NVARCHAR(2000) NULL, quest_order INT NOT NULL,
 points INT NOT NULL DEFAULT 0, status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
 created_at DATETIMEOFFSET(6) NOT NULL, updated_at DATETIMEOFFSET(6) NOT NULL,
 CONSTRAINT FK_quest_tour FOREIGN KEY(tour_id) REFERENCES dbo.tours(id),
 CONSTRAINT UQ_quest_tour_order UNIQUE(tour_id,quest_order),
 CONSTRAINT CK_quest_status CHECK(status IN ('ACTIVE','INACTIVE')));
GO
IF OBJECT_ID(N'dbo.tour_participants',N'U') IS NULL
CREATE TABLE dbo.tour_participants(
 id VARCHAR(36) NOT NULL PRIMARY KEY, tour_id VARCHAR(64) NOT NULL, user_id VARCHAR(64) NOT NULL,
 joined_at DATETIMEOFFSET(6) NOT NULL,
 CONSTRAINT FK_participant_tour FOREIGN KEY(tour_id) REFERENCES dbo.tours(id),
 CONSTRAINT UQ_participant UNIQUE(tour_id,user_id));
GO
IF OBJECT_ID(N'dbo.tour_pois',N'U') IS NULL
CREATE TABLE dbo.tour_pois(
 id VARCHAR(36) NOT NULL PRIMARY KEY, tour_id VARCHAR(64) NOT NULL, poi_id VARCHAR(64) NOT NULL,
 display_order INT NOT NULL DEFAULT 1,
 CONSTRAINT FK_tourpoi_tour FOREIGN KEY(tour_id) REFERENCES dbo.tours(id),
 CONSTRAINT UQ_tour_poi UNIQUE(tour_id,poi_id));
GO
IF OBJECT_ID(N'dbo.idempotency_keys',N'U') IS NULL
CREATE TABLE dbo.idempotency_keys(
 id VARCHAR(36) NOT NULL PRIMARY KEY, idem_key VARCHAR(128) NOT NULL,
 endpoint VARCHAR(200) NOT NULL, created_at DATETIMEOFFSET(6) NOT NULL,
 CONSTRAINT UQ_idem_key_endpoint UNIQUE(idem_key,endpoint));
GO
