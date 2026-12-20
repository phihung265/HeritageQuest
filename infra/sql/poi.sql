IF SUSER_ID('hq_poi') IS NULL CREATE LOGIN hq_poi WITH PASSWORD = '$(PoiPassword)';
GO
USE HQ_POIContent;
GO
IF USER_ID('hq_poi') IS NULL CREATE USER hq_poi FOR LOGIN hq_poi;
IF EXISTS (SELECT 1 FROM sys.database_principals WHERE name='hq_poi' AND sid<>SUSER_SID('hq_poi'))
    ALTER USER hq_poi WITH LOGIN = hq_poi;
IF OBJECT_ID('dbo.Pois') IS NULL
CREATE TABLE dbo.Pois (
    poiId varchar(64) COLLATE Latin1_General_100_BIN2 PRIMARY KEY,
    ownerId varchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL,
    name nvarchar(120) NOT NULL,
    description nvarchar(1200) NOT NULL,
    latitude float NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude float NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    geofenceRadius int NOT NULL CHECK (geofenceRadius BETWEEN 1 AND 5000),
    status varchar(10) NOT NULL CHECK (status IN ('ACTIVE','INACTIVE')),
    contentId varchar(64) NULL,
    story nvarchar(3000) NULL,
    revision int NOT NULL DEFAULT 1
);
GRANT SELECT, INSERT, UPDATE ON dbo.Pois TO hq_poi;
GO
-- Keep reads on the new tables. The two original columns are migration sources only.
IF COL_LENGTH('dbo.Pois','hidden') IS NULL ALTER TABLE dbo.Pois ADD hidden bit NOT NULL DEFAULT 0;
IF OBJECT_ID('dbo.POIContents') IS NULL
CREATE TABLE dbo.POIContents (
    poiId varchar(64) COLLATE Latin1_General_100_BIN2 PRIMARY KEY REFERENCES dbo.Pois,
    contentId varchar(64) COLLATE Latin1_General_100_BIN2 NOT NULL UNIQUE,
    story nvarchar(3000) NOT NULL
);
IF OBJECT_ID('dbo.POIImages') IS NULL
CREATE TABLE dbo.POIImages (
    poiId varchar(64) COLLATE Latin1_General_100_BIN2 PRIMARY KEY REFERENCES dbo.Pois,
    imageUrl nvarchar(1000) NOT NULL
);
GRANT SELECT,INSERT,UPDATE ON dbo.POIContents TO hq_poi;
GRANT SELECT,INSERT,UPDATE,DELETE ON dbo.POIImages TO hq_poi;
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.Pois') AND name='IX_pois_visible')
    CREATE INDEX IX_pois_visible ON dbo.Pois(hidden,status) INCLUDE (name);
GO
INSERT dbo.POIContents(poiId,contentId,story)
SELECT p.poiId,p.contentId,p.story FROM dbo.Pois p
WHERE p.contentId IS NOT NULL AND p.story IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM dbo.POIContents c WHERE c.poiId=p.poiId);
GO
