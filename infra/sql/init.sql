SET NOCOUNT ON;
IF DB_ID('HQ_POIContent') IS NULL EXEC('CREATE DATABASE HQ_POIContent');
GO
IF DB_ID('HQ_TourQuest') IS NULL EXEC('CREATE DATABASE HQ_TourQuest');
GO
IF DB_ID('HQ_CheckIn') IS NULL EXEC('CREATE DATABASE HQ_CheckIn');
GO
IF DB_ID('HQ_Reward') IS NULL EXEC('CREATE DATABASE HQ_Reward COLLATE Latin1_General_100_BIN2');
GO
IF SUSER_ID('hq_checkin') IS NULL CREATE LOGIN hq_checkin WITH PASSWORD = '$(CheckinPassword)';
GO
USE HQ_CheckIn;
IF USER_ID('hq_checkin') IS NULL CREATE USER hq_checkin FOR LOGIN hq_checkin;
IF EXISTS (SELECT 1 FROM sys.database_principals WHERE name='hq_checkin' AND sid<>SUSER_SID('hq_checkin'))
    ALTER USER hq_checkin WITH LOGIN = hq_checkin;
IF IS_ROLEMEMBER('db_datareader','hq_checkin') = 0 ALTER ROLE db_datareader ADD MEMBER hq_checkin;
IF IS_ROLEMEMBER('db_datawriter','hq_checkin') = 0 ALTER ROLE db_datawriter ADD MEMBER hq_checkin;
GO
