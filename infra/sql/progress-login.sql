IF SUSER_ID('hq_progress') IS NULL
    CREATE LOGIN hq_progress WITH PASSWORD = '$(ProgressPassword)';
GO
USE heritage_progress;
IF USER_ID('hq_progress') IS NULL CREATE USER hq_progress FOR LOGIN hq_progress;
IF IS_ROLEMEMBER('db_datareader', 'hq_progress') = 0 ALTER ROLE db_datareader ADD MEMBER hq_progress;
IF IS_ROLEMEMBER('db_datawriter', 'hq_progress') = 0 ALTER ROLE db_datawriter ADD MEMBER hq_progress;
GO
