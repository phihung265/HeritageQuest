IF DB_ID(N'HQ_Auth') IS NULL CREATE DATABASE HQ_Auth;
GO
IF SUSER_ID('hq_auth') IS NULL CREATE LOGIN hq_auth WITH PASSWORD = '$(AuthPassword)';
GO
USE HQ_Auth;
GO
SET XACT_ABORT ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
BEGIN TRANSACTION;
IF OBJECT_ID('dbo.Accounts', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.Accounts (
        userId varchar(64) COLLATE Latin1_General_100_BIN2 NOT NULL PRIMARY KEY,
        email nvarchar(254) NULL,
        displayName nvarchar(80) NOT NULL,
        passwordHash varchar(60) NULL,
        role varchar(12) NOT NULL DEFAULT 'TOURIST' CHECK (role IN ('TOURIST','ORGANIZER','ADMIN')),
        createdAt datetime2 NOT NULL DEFAULT SYSUTCDATETIME(),
        CONSTRAINT CK_Account_Type CHECK (
            (email IS NULL AND passwordHash IS NULL AND role='TOURIST') OR
            (email IS NOT NULL AND passwordHash IS NOT NULL))
    );
    CREATE UNIQUE INDEX UX_Accounts_email ON dbo.Accounts(email) WHERE email IS NOT NULL;
END;
IF OBJECT_ID('dbo.Sessions', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.Sessions (
        sessionId varchar(36) NOT NULL PRIMARY KEY,
        userId varchar(64) COLLATE Latin1_General_100_BIN2 NOT NULL REFERENCES dbo.Accounts(userId),
        refreshHash binary(32) NOT NULL UNIQUE,
        expiresAt datetime2 NOT NULL
    );
    CREATE INDEX IX_Sessions_user ON dbo.Sessions(userId);
    CREATE INDEX IX_Sessions_expiry ON dbo.Sessions(expiresAt);
END;
IF USER_ID('hq_auth') IS NULL CREATE USER hq_auth FOR LOGIN hq_auth;
IF EXISTS (SELECT 1 FROM sys.database_principals WHERE name='hq_auth' AND sid<>SUSER_SID('hq_auth'))
    ALTER USER hq_auth WITH LOGIN = hq_auth;
GRANT SELECT, INSERT ON dbo.Accounts TO hq_auth;
GRANT UPDATE ON dbo.Accounts(email, displayName, passwordHash) TO hq_auth;
GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.Sessions TO hq_auth;
COMMIT;
GO
