-- =====================================================================
-- HeritageQuest — Progress Service
-- File: schema.sql  (CHẠY BẰNG TAY trong SSMS — xem HUONG-DAN.md bước 2)
-- Database logic: heritage_progress (1 trong 5 DB riêng trên cùng 1 instance
-- SQL Server; KHÔNG JOIN chéo DB, chỉ lưu ID của service khác dạng String)
-- Lưu ý: file này KHÔNG được Spring Boot tự chạy (ddl-auto=validate).
-- Chạy xong file này thì chạy tiếp data.sql để seed dữ liệu mẫu.
-- =====================================================================

IF NOT EXISTS (SELECT * FROM sys.databases WHERE name = N'heritage_progress')
BEGIN
    CREATE DATABASE heritage_progress;
END
GO

USE heritage_progress;
GO

-- ---------------------------------------------------------------------
-- 1. user_tour_progress — tiến độ tổng của user trong 1 tour
-- ---------------------------------------------------------------------
IF OBJECT_ID(N'dbo.user_tour_progress', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.user_tour_progress (
        id               VARCHAR(36)    NOT NULL,
        user_id          VARCHAR(64)    NOT NULL,
        tour_id          VARCHAR(64)    NOT NULL,
        total_quests     INT            NOT NULL DEFAULT 0,
        completed_quests INT            NOT NULL DEFAULT 0,
        progress_percent DECIMAL(5,1)   NOT NULL DEFAULT 0.0,
        status           VARCHAR(20)    NOT NULL DEFAULT 'NOT_STARTED',
        started_at       DATETIMEOFFSET(6)      NULL,
        completed_at     DATETIMEOFFSET(6)      NULL,
        updated_at       DATETIMEOFFSET(6)      NOT NULL,
        CONSTRAINT PK_user_tour_progress PRIMARY KEY (id),
        CONSTRAINT UQ_user_tour UNIQUE (user_id, tour_id),
        CONSTRAINT CK_user_tour_status CHECK (status IN ('NOT_STARTED','IN_PROGRESS','COMPLETED'))
    );
    CREATE INDEX IX_user_tour_progress_user ON dbo.user_tour_progress (user_id);
END
GO

-- ---------------------------------------------------------------------
-- 2. quest_progress — tiến độ từng nhiệm vụ của user
-- ---------------------------------------------------------------------
IF OBJECT_ID(N'dbo.quest_progress', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.quest_progress (
        id            VARCHAR(36) NOT NULL,
        user_id       VARCHAR(64) NOT NULL,
        tour_id       VARCHAR(64) NOT NULL,
        quest_id      VARCHAR(64) NOT NULL,
        poi_id        VARCHAR(64) NULL,
        status        VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED',
        earned_points INT         NOT NULL DEFAULT 0,
        check_in_id   VARCHAR(64) NULL,
        completed_at  DATETIMEOFFSET(6)   NULL,
        updated_at    DATETIMEOFFSET(6)   NOT NULL,
        CONSTRAINT PK_quest_progress PRIMARY KEY (id),
        CONSTRAINT UQ_user_tour_quest UNIQUE (user_id, tour_id, quest_id),
        CONSTRAINT CK_quest_status CHECK (status IN ('NOT_STARTED','IN_PROGRESS','COMPLETED'))
    );
    CREATE INDEX IX_quest_progress_user_tour ON dbo.quest_progress (user_id, tour_id);
END
GO

-- ---------------------------------------------------------------------
-- 3. content_unlocks — nội dung đã mở khóa cho user
-- ---------------------------------------------------------------------
IF OBJECT_ID(N'dbo.content_unlocks', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.content_unlocks (
        id          VARCHAR(36) NOT NULL,
        user_id     VARCHAR(64) NOT NULL,
        tour_id     VARCHAR(64) NOT NULL,
        quest_id    VARCHAR(64) NULL,
        content_id  VARCHAR(64) NOT NULL,
        unlocked_at DATETIMEOFFSET(6)   NOT NULL,
        source      VARCHAR(20) NOT NULL,
        CONSTRAINT PK_content_unlocks PRIMARY KEY (id),
        CONSTRAINT UQ_user_content UNIQUE (user_id, content_id),
        CONSTRAINT CK_unlock_source CHECK (source IN ('QUEST_COMPLETED','TOUR_COMPLETED'))
    );
    CREATE INDEX IX_content_unlocks_user_tour ON dbo.content_unlocks (user_id, tour_id);
END
GO

-- ---------------------------------------------------------------------
-- 4. content_unlock_rules — quy tắc mở khóa (dữ liệu cấu hình)
-- ---------------------------------------------------------------------
IF OBJECT_ID(N'dbo.content_unlock_rules', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.content_unlock_rules (
        id           VARCHAR(36) NOT NULL,
        tour_id      VARCHAR(64) NOT NULL,
        quest_id     VARCHAR(64) NULL,
        content_id   VARCHAR(64) NOT NULL,
        trigger_type VARCHAR(20) NOT NULL,
        CONSTRAINT PK_content_unlock_rules PRIMARY KEY (id),
        CONSTRAINT CK_rule_trigger CHECK (trigger_type IN ('QUEST_COMPLETED','TOUR_COMPLETED'))
    );
    CREATE INDEX IX_unlock_rules_tour_quest ON dbo.content_unlock_rules (tour_id, quest_id);
END
GO

-- ---------------------------------------------------------------------
-- 5. processed_checkins — idempotency cho API check-in
-- ---------------------------------------------------------------------
IF OBJECT_ID(N'dbo.processed_checkins', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.processed_checkins (
        check_in_id     VARCHAR(64)  NOT NULL,
        idempotency_key VARCHAR(128) NOT NULL,
        user_id         VARCHAR(64)  NOT NULL,
        tour_id         VARCHAR(64)  NOT NULL,
        quest_id        VARCHAR(64)  NOT NULL,
        response_json   NVARCHAR(MAX) NOT NULL,
        created_at      DATETIMEOFFSET(6)    NOT NULL,
        CONSTRAINT PK_processed_checkins PRIMARY KEY (check_in_id),
        CONSTRAINT UQ_idempotency_key UNIQUE (idempotency_key)
    );
END
GO

-- ---------------------------------------------------------------------
-- 6. experience_history — lịch sử trải nghiệm (append-only)
-- ---------------------------------------------------------------------
IF OBJECT_ID(N'dbo.experience_history', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.experience_history (
        id         VARCHAR(36) NOT NULL,
        user_id    VARCHAR(64) NOT NULL,
        tour_id    VARCHAR(64) NOT NULL,
        quest_id   VARCHAR(64) NULL,
        event_type VARCHAR(30) NOT NULL,
        title      NVARCHAR(255) NOT NULL,
        detail     NVARCHAR(MAX) NULL,
        created_at DATETIMEOFFSET(6) NOT NULL,
        CONSTRAINT PK_experience_history PRIMARY KEY (id),
        CONSTRAINT CK_history_event CHECK (event_type IN (
            'CHECKIN_COMPLETED','CONTENT_UNLOCKED','TOUR_COMPLETED',
            'REWARD_REQUESTED','REWARD_GRANTED','REWARD_FAILED'))
    );
    CREATE INDEX IX_history_user_tour ON dbo.experience_history (user_id, tour_id, created_at DESC);
END
GO

-- ---------------------------------------------------------------------
-- 7. reward_outbox — hàng đợi gửi yêu cầu trao thưởng sang Reward Service
-- ---------------------------------------------------------------------
IF OBJECT_ID(N'dbo.reward_outbox', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.reward_outbox (
        id            VARCHAR(36) NOT NULL,
        user_id       VARCHAR(64) NOT NULL,
        tour_id       VARCHAR(64) NOT NULL,
        quest_id      VARCHAR(64) NULL,
        reward_type   VARCHAR(10) NOT NULL,
        points        INT         NOT NULL DEFAULT 0,
        payload_json  NVARCHAR(MAX) NOT NULL,
        status        VARCHAR(10) NOT NULL DEFAULT 'PENDING',
        attempts      INT         NOT NULL DEFAULT 0,
        next_retry_at DATETIMEOFFSET(6)   NULL,
        last_error    NVARCHAR(MAX) NULL,
        created_at    DATETIMEOFFSET(6)   NOT NULL,
        updated_at    DATETIMEOFFSET(6)   NOT NULL,
        CONSTRAINT PK_reward_outbox PRIMARY KEY (id),
        CONSTRAINT CK_outbox_status CHECK (status IN ('PENDING','SENT','FAILED','DEAD')),
        CONSTRAINT CK_reward_type CHECK (reward_type IN ('QUEST','TOUR'))
    );
    CREATE INDEX IX_outbox_retry ON dbo.reward_outbox (status, next_retry_at);
END
GO

-- ---------------------------------------------------------------------
-- 8. tour_quest_count — tổng số nhiệm vụ của mỗi tour
-- ---------------------------------------------------------------------
IF OBJECT_ID(N'dbo.tour_quest_count', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.tour_quest_count (
        tour_id      VARCHAR(64) NOT NULL,
        total_quests INT         NOT NULL DEFAULT 0,
        updated_at   DATETIMEOFFSET(6)   NOT NULL,
        CONSTRAINT PK_tour_quest_count PRIMARY KEY (tour_id)
    );
END
GO

-- A late retry must never overwrite a newer draft definition.
IF COL_LENGTH('dbo.tour_quest_count','definition_revision') IS NULL
    ALTER TABLE dbo.tour_quest_count ADD definition_revision INT NULL;
GO

-- Match the case-sensitive JWT subject used by Check-in, Tour and Reward.
IF COL_LENGTH('dbo.processed_checkins','request_payload') IS NULL
    ALTER TABLE dbo.processed_checkins ADD request_payload varchar(512) NULL;
GO
SET XACT_ABORT ON;
IF COL_LENGTH('dbo.user_tour_progress','user_id') = 64
BEGIN
    BEGIN TRANSACTION;
    ALTER TABLE dbo.user_tour_progress DROP CONSTRAINT UQ_user_tour;
    ALTER TABLE dbo.quest_progress DROP CONSTRAINT UQ_user_tour_quest;
    ALTER TABLE dbo.content_unlocks DROP CONSTRAINT UQ_user_content;
    DROP INDEX IX_user_tour_progress_user ON dbo.user_tour_progress;
    DROP INDEX IX_quest_progress_user_tour ON dbo.quest_progress;
    DROP INDEX IF EXISTS IX_content_unlocks_user_tour ON dbo.content_unlocks;
    DROP INDEX IX_history_user_tour ON dbo.experience_history;

    ALTER TABLE dbo.user_tour_progress ALTER COLUMN user_id varchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL;
    ALTER TABLE dbo.quest_progress ALTER COLUMN user_id varchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL;
    ALTER TABLE dbo.content_unlocks ALTER COLUMN user_id varchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL;
    ALTER TABLE dbo.experience_history ALTER COLUMN user_id varchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL;
    ALTER TABLE dbo.processed_checkins ALTER COLUMN user_id varchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL;
    ALTER TABLE dbo.reward_outbox ALTER COLUMN user_id varchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL;

    ALTER TABLE dbo.user_tour_progress ADD CONSTRAINT UQ_user_tour UNIQUE (user_id,tour_id);
    ALTER TABLE dbo.quest_progress ADD CONSTRAINT UQ_user_tour_quest UNIQUE (user_id,tour_id,quest_id);
    ALTER TABLE dbo.content_unlocks ADD CONSTRAINT UQ_user_content UNIQUE (user_id,content_id);
    CREATE INDEX IX_user_tour_progress_user ON dbo.user_tour_progress (user_id);
    CREATE INDEX IX_quest_progress_user_tour ON dbo.quest_progress (user_id,tour_id);
    CREATE INDEX IX_content_unlocks_user_tour ON dbo.content_unlocks (user_id,tour_id);
    CREATE INDEX IX_history_user_tour ON dbo.experience_history (user_id,tour_id,created_at DESC);
    COMMIT TRANSACTION;
END
GO

-- Older builds queued separate QUEST and TOUR requests for the same check-in.
-- Give both rows the same UUID and grant so a retry returns the same receipt.
;WITH legacy AS (
    SELECT id, user_id, tour_id, quest_id, JSON_VALUE(payload_json, '$.checkInId') AS check_in_id,
           MIN(id) OVER (PARTITION BY JSON_VALUE(payload_json, '$.checkInId')) AS grant_key,
           MAX(points) OVER (PARTITION BY JSON_VALUE(payload_json, '$.checkInId')) AS earned_points,
           MAX(CASE WHEN reward_type = 'TOUR' THEN 1 ELSE 0 END)
               OVER (PARTITION BY JSON_VALUE(payload_json, '$.checkInId')) AS tour_completed
    FROM dbo.reward_outbox
    WHERE JSON_VALUE(payload_json, '$.checkInId') IS NOT NULL
)
UPDATE o SET payload_json = (
    SELECT l.grant_key AS idempotencyKey, l.check_in_id AS [grant.checkInId],
           l.user_id AS [grant.userId], l.tour_id AS [grant.tourId], l.quest_id AS [grant.questId],
           l.earned_points AS [grant.earnedPoints], CAST(l.tour_completed AS bit) AS [grant.isTourCompleted]
    FOR JSON PATH, WITHOUT_ARRAY_WRAPPER
)
FROM dbo.reward_outbox o JOIN legacy l ON l.id = o.id;
GO

PRINT N'Đã tạo xong database heritage_progress và 8 bảng.';
GO
