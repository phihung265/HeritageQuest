IF SUSER_ID('hq_tour') IS NULL CREATE LOGIN hq_tour WITH PASSWORD = '$(TourPassword)';
GO
USE HQ_TourQuest;
GO
IF USER_ID('hq_tour') IS NULL CREATE USER hq_tour FOR LOGIN hq_tour;
IF OBJECT_ID('dbo.Tours') IS NULL
CREATE TABLE dbo.Tours (
    tourId varchar(64) COLLATE Latin1_General_100_BIN2 PRIMARY KEY,
    name nvarchar(120) NOT NULL
);
IF OBJECT_ID('dbo.Quests') IS NULL
CREATE TABLE dbo.Quests (
    questId varchar(64) COLLATE Latin1_General_100_BIN2 PRIMARY KEY,
    tourId varchar(64) COLLATE Latin1_General_100_BIN2 NOT NULL REFERENCES dbo.Tours,
    poiId varchar(64) NOT NULL,
    questOrder int NOT NULL CHECK (questOrder > 0),
    expectedPoints int NOT NULL CHECK (expectedPoints >= 0),
    active bit NOT NULL DEFAULT 1,
    UNIQUE(tourId, questOrder)
);
IF OBJECT_ID('dbo.TourParticipants') IS NULL
CREATE TABLE dbo.TourParticipants (
    tourId varchar(64) COLLATE Latin1_General_100_BIN2 NOT NULL REFERENCES dbo.Tours,
    userId varchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL,
    joinedAt datetime2 NOT NULL DEFAULT SYSUTCDATETIME(),
    PRIMARY KEY(tourId,userId)
);
IF COL_LENGTH('dbo.Tours','ownerId') IS NULL
    ALTER TABLE dbo.Tours ADD ownerId varchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL DEFAULT 'hq-curator',
        state varchar(12) NOT NULL DEFAULT 'PUBLISHED' CHECK(state IN ('DRAFT','PUBLISHED','ARCHIVED')),
        revision int NOT NULL DEFAULT 1;
GRANT SELECT, INSERT, UPDATE ON dbo.Tours TO hq_tour;
GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.Quests TO hq_tour;
GRANT SELECT, INSERT ON dbo.TourParticipants TO hq_tour;
GO
INSERT INTO dbo.Tours(tourId,name)
SELECT id,title FROM (VALUES ('tour-101',N'Văn Miếu – Quốc Tử Giám'),
 ('tour-102',N'Hoàng thành Thăng Long'),('tour-103',N'Chùa Một Cột')) s(id,title)
WHERE NOT EXISTS (SELECT 1 FROM dbo.Tours t WHERE t.tourId=s.id COLLATE Latin1_General_100_BIN2);

INSERT dbo.Quests(questId,tourId,poiId,questOrder,expectedPoints)
SELECT * FROM (VALUES
 ('quest-201','tour-101','poi-001',1,50), ('quest-202','tour-101','poi-002',2,40),
 ('quest-203','tour-101','poi-003',3,40), ('quest-204','tour-101','poi-004',4,50),
 ('quest-211','tour-102','poi-011',1,50), ('quest-212','tour-102','poi-012',2,40),
 ('quest-213','tour-102','poi-013',3,50), ('quest-221','tour-103','poi-021',1,50),
 ('quest-222','tour-103','poi-022',2,40)) s(id,tour,poi,seq,points)
WHERE NOT EXISTS (SELECT 1 FROM dbo.Quests q WHERE q.questId=s.id COLLATE Latin1_General_100_BIN2);
IF NOT EXISTS (SELECT 1 FROM dbo.TourParticipants WHERE tourId='tour-101' AND userId='usr-888')
    INSERT dbo.TourParticipants(tourId,userId) VALUES ('tour-101','usr-888');
GO
