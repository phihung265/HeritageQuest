IF SUSER_ID('hq_tour') IS NULL CREATE LOGIN hq_tour WITH PASSWORD = '$(TourPassword)';
GO
USE HQ_TourQuest;
GO
IF USER_ID('hq_tour') IS NULL CREATE USER hq_tour FOR LOGIN hq_tour;
IF EXISTS (SELECT 1 FROM sys.database_principals WHERE name='hq_tour' AND sid<>SUSER_SID('hq_tour'))
    ALTER USER hq_tour WITH LOGIN = hq_tour;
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
