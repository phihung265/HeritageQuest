-- Baseline compatible with existing SQL Server installations created by Hibernate.
USE HQ_Reward;
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF OBJECT_ID('dbo.reward_write_lock','U') IS NULL
    CREATE TABLE dbo.reward_write_lock (id int NOT NULL PRIMARY KEY);
IF OBJECT_ID('dbo.badges','U') IS NULL
    CREATE TABLE dbo.badges (
        code varchar(40) NOT NULL PRIMARY KEY,
        active bit NOT NULL,
        description nvarchar(500) NOT NULL,
        name nvarchar(100) NOT NULL,
        [rule] varchar(30) NOT NULL CHECK ([rule] IN ('QUEST_COUNT','TOUR_COMPLETED')),
        threshold int NOT NULL CHECK (threshold>0)
    );
IF OBJECT_ID('dbo.reward_transactions','U') IS NULL
BEGIN
    CREATE TABLE dbo.reward_transactions (
        id uniqueidentifier NOT NULL PRIMARY KEY,
        awarded_at datetimeoffset(7) NOT NULL,
        check_in_id varchar(100) NOT NULL,
        idempotency_key uniqueidentifier NOT NULL,
        points int NOT NULL CHECK (points>=0),
        quest_id varchar(128) NOT NULL,
        tour_completed bit NOT NULL,
        tour_id varchar(128) NOT NULL,
        user_id varchar(128) NOT NULL,
        CONSTRAINT uk_reward_key UNIQUE (idempotency_key),
        CONSTRAINT uk_reward_checkin UNIQUE (check_in_id),
        CONSTRAINT uk_reward_quest UNIQUE (user_id,tour_id,quest_id)
    );
    CREATE INDEX ix_reward_user ON dbo.reward_transactions(user_id);
    CREATE INDEX ix_reward_tour_user ON dbo.reward_transactions(tour_id,user_id);
END;
IF OBJECT_ID('dbo.user_badges','U') IS NULL
BEGIN
    CREATE TABLE dbo.user_badges (
        id uniqueidentifier NOT NULL PRIMARY KEY,
        awarded_at datetimeoffset(7) NOT NULL,
        user_id varchar(128) NOT NULL,
        badge_code varchar(40) NOT NULL REFERENCES dbo.badges(code),
        reward_transaction_id uniqueidentifier NOT NULL REFERENCES dbo.reward_transactions(id),
        CONSTRAINT uk_user_badge UNIQUE (user_id,badge_code)
    );
    CREATE INDEX ix_badge_transaction ON dbo.user_badges(reward_transaction_id);
END;
COMMIT;
GO
