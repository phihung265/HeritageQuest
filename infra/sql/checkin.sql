USE HQ_CheckIn;
GO
IF OBJECT_ID('dbo.CheckIns') IS NULL
CREATE TABLE dbo.CheckIns (
  checkInId uniqueidentifier PRIMARY KEY,
  userId nvarchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL,
  tourId nvarchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL,
  questId nvarchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL,
  poiId nvarchar(128) NOT NULL,
  verifiedAt datetime2 NOT NULL,
  earnedPoints int NOT NULL,
  syncState varchar(12) NOT NULL DEFAULT 'PENDING',
  tries int NOT NULL DEFAULT 0,
  nextTry datetime2 NOT NULL DEFAULT SYSUTCDATETIME(),
  UNIQUE(userId,tourId,questId)
);
IF OBJECT_ID('dbo.CheckInAttempts') IS NULL
CREATE TABLE dbo.CheckInAttempts (
  userId nvarchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL,
  requestKey uniqueidentifier NOT NULL,
  payloadHash char(64) NOT NULL,
  httpStatus int NOT NULL,
  response nvarchar(max) NOT NULL,
  createdAt datetime2 NOT NULL DEFAULT SYSUTCDATETIME(),
  PRIMARY KEY(userId,requestKey)
);
