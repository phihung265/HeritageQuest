USE master;
IF CONVERT(sysname, DATABASEPROPERTYEX('HQ_Reward', 'Collation')) <> 'Latin1_General_100_BIN2'
BEGIN
    IF EXISTS (SELECT 1 FROM HQ_Reward.sys.tables WHERE is_ms_shipped = 0)
        THROW 50001, 'HQ_Reward has tables with an older collation. Review before migrating.', 1;
    ALTER DATABASE HQ_Reward COLLATE Latin1_General_100_BIN2;
END;
GO
IF SUSER_ID('hq_reward') IS NULL
    CREATE LOGIN hq_reward WITH PASSWORD = '$(RewardPassword)';
GO
USE HQ_Reward;

-- Upgrade columns from the first Reward schema.
IF COL_LENGTH('dbo.badges', 'name') = 100
    ALTER TABLE dbo.badges ALTER COLUMN name nvarchar(100) NOT NULL;
IF COL_LENGTH('dbo.badges', 'description') = 500
    ALTER TABLE dbo.badges ALTER COLUMN description nvarchar(500) NOT NULL;
IF COL_LENGTH('dbo.reward_transactions', 'user_id') = 100
    ALTER TABLE dbo.reward_transactions ALTER COLUMN user_id varchar(128) NOT NULL;
IF COL_LENGTH('dbo.reward_transactions', 'tour_id') = 100
    ALTER TABLE dbo.reward_transactions ALTER COLUMN tour_id varchar(128) NOT NULL;
IF COL_LENGTH('dbo.reward_transactions', 'quest_id') = 100
    ALTER TABLE dbo.reward_transactions ALTER COLUMN quest_id varchar(128) NOT NULL;
IF COL_LENGTH('dbo.user_badges', 'user_id') = 100
    ALTER TABLE dbo.user_badges ALTER COLUMN user_id varchar(128) NOT NULL;
GO

IF USER_ID('hq_reward') IS NULL
    CREATE USER hq_reward FOR LOGIN hq_reward;
IF EXISTS (SELECT 1 FROM sys.database_principals WHERE name='hq_reward' AND sid<>SUSER_SID('hq_reward'))
    ALTER USER hq_reward WITH LOGIN = hq_reward;
IF IS_ROLEMEMBER('db_datareader', 'hq_reward') = 0
    ALTER ROLE db_datareader ADD MEMBER hq_reward;
IF IS_ROLEMEMBER('db_datawriter', 'hq_reward') = 0
    ALTER ROLE db_datawriter ADD MEMBER hq_reward;
IF IS_ROLEMEMBER('db_ddladmin', 'hq_reward') = 1
    ALTER ROLE db_ddladmin DROP MEMBER hq_reward;
GO
