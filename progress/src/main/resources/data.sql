-- =====================================================================
-- HeritageQuest — Progress Service
-- File: data.sql  (CHẠY BẰNG TAY trong SSMS sau schema.sql — xem HUONG-DAN.md)
-- Seed dữ liệu mẫu: 3 tour di sản Hà Nội + quy tắc mở khóa + 1 user demo
-- (usr-888 đã hoàn thành 1/4 nhiệm vụ tour-101, đúng ví dụ trong contract).
-- File chạy lại được (mọi INSERT đều có IF NOT EXISTS).
-- =====================================================================

USE heritage_progress;
GO

-- ---------------------------------------------------------------------
-- Tổng số nhiệm vụ mỗi tour (bảng tour_quest_count)
-- ---------------------------------------------------------------------
IF NOT EXISTS (SELECT 1 FROM dbo.tour_quest_count WHERE tour_id = 'tour-101')
    INSERT INTO dbo.tour_quest_count (tour_id, total_quests, updated_at)
    VALUES ('tour-101', 4, SYSUTCDATETIME());

IF NOT EXISTS (SELECT 1 FROM dbo.tour_quest_count WHERE tour_id = 'tour-102')
    INSERT INTO dbo.tour_quest_count (tour_id, total_quests, updated_at)
    VALUES ('tour-102', 3, SYSUTCDATETIME());

IF NOT EXISTS (SELECT 1 FROM dbo.tour_quest_count WHERE tour_id = 'tour-103')
    INSERT INTO dbo.tour_quest_count (tour_id, total_quests, updated_at)
    VALUES ('tour-103', 2, SYSUTCDATETIME());
GO

-- ---------------------------------------------------------------------
-- Quy tắc mở khóa nội dung (bảng content_unlock_rules)
-- Tour 101: Khám phá Văn Miếu – Quốc Tử Giám
--   quest-201 Khuê Văn Các (poi-001, 50 điểm) -> cnt-001-secret-audio
--   (đúng ví dụ trong API Contract v1.0 mục 4.3)
--   quest-202 Nhà Bia Tiến sĩ (poi-002, 40 điểm) -> cnt-002-audio-bia-tien-si
--   quest-203 Văn Miếu Môn (poi-003, 40 điểm) -> cnt-003-anh-van-mieu-xua
--   quest-204 Khu Thái Học (poi-004, 50 điểm) -> cnt-004-audio-khu-thai-hoc
--   Hoàn thành tour -> cnt-101-chung-nhan-van-mieu
-- Tour 102: Hoàng thành Thăng Long
--   quest-211 Điện Kính Thiên (poi-011) -> cnt-011-audio-dien-kinh-thien
--   quest-212 Cột cờ Hà Nội (poi-012) -> cnt-012-anh-cot-co-ha-noi
--   quest-213 Hậu Lâu (poi-013) -> cnt-013-audio-hau-lau
--   Hoàn thành tour -> cnt-102-chung-nhan-hoang-thanh
-- Tour 103: Chùa Một Cột
--   quest-221 Chùa Một Cột (poi-021) -> cnt-021-audio-chua-mot-cot
--   quest-222 Tháp đá (poi-022) -> cnt-022-anh-thap-da
--   Hoàn thành tour -> cnt-103-chung-nhan-chua-mot-cot
-- ---------------------------------------------------------------------
IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-001-secret-audio')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-101', 'quest-201', 'cnt-001-secret-audio', 'QUEST_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-002-audio-bia-tien-si')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-101', 'quest-202', 'cnt-002-audio-bia-tien-si', 'QUEST_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-003-anh-van-mieu-xua')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-101', 'quest-203', 'cnt-003-anh-van-mieu-xua', 'QUEST_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-004-audio-khu-thai-hoc')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-101', 'quest-204', 'cnt-004-audio-khu-thai-hoc', 'QUEST_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-101-chung-nhan-van-mieu')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-101', NULL, 'cnt-101-chung-nhan-van-mieu', 'TOUR_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-011-audio-dien-kinh-thien')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-102', 'quest-211', 'cnt-011-audio-dien-kinh-thien', 'QUEST_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-012-anh-cot-co-ha-noi')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-102', 'quest-212', 'cnt-012-anh-cot-co-ha-noi', 'QUEST_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-013-audio-hau-lau')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-102', 'quest-213', 'cnt-013-audio-hau-lau', 'QUEST_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-102-chung-nhan-hoang-thanh')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-102', NULL, 'cnt-102-chung-nhan-hoang-thanh', 'TOUR_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-021-audio-chua-mot-cot')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-103', 'quest-221', 'cnt-021-audio-chua-mot-cot', 'QUEST_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-022-anh-thap-da')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-103', 'quest-222', 'cnt-022-anh-thap-da', 'QUEST_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlock_rules WHERE content_id = 'cnt-103-chung-nhan-chua-mot-cot')
    INSERT INTO dbo.content_unlock_rules (id, tour_id, quest_id, content_id, trigger_type)
    VALUES (NEWID(), 'tour-103', NULL, 'cnt-103-chung-nhan-chua-mot-cot', 'TOUR_COMPLETED');
GO

-- ---------------------------------------------------------------------
-- User demo usr-888: đã hoàn thành 1/4 nhiệm vụ tour-101 (quest-201)
-- Đúng ví dụ trong contract: tourProgressPercent 25.0, quest COMPLETED,
-- đã mở khóa cnt-001-secret-audio.
-- ---------------------------------------------------------------------
IF NOT EXISTS (SELECT 1 FROM dbo.user_tour_progress WHERE user_id = 'usr-888' AND tour_id = 'tour-101')
    INSERT INTO dbo.user_tour_progress
        (id, user_id, tour_id, total_quests, completed_quests, progress_percent, status, started_at, completed_at, updated_at)
    VALUES (NEWID(), 'usr-888', 'tour-101', 4, 1, 25.0, 'IN_PROGRESS',
            DATEADD(HOUR, -2, SYSUTCDATETIME()), NULL, SYSUTCDATETIME());

IF NOT EXISTS (SELECT 1 FROM dbo.quest_progress WHERE user_id = 'usr-888' AND tour_id = 'tour-101' AND quest_id = 'quest-201')
    INSERT INTO dbo.quest_progress
        (id, user_id, tour_id, quest_id, poi_id, status, earned_points, check_in_id, completed_at, updated_at)
    VALUES (NEWID(), 'usr-888', 'tour-101', 'quest-201', 'poi-001', 'COMPLETED', 50, 'chk-9999',
            DATEADD(HOUR, -2, SYSUTCDATETIME()), SYSUTCDATETIME());

IF NOT EXISTS (SELECT 1 FROM dbo.content_unlocks WHERE user_id = 'usr-888' AND content_id = 'cnt-001-secret-audio')
    INSERT INTO dbo.content_unlocks
        (id, user_id, tour_id, quest_id, content_id, unlocked_at, source)
    VALUES (NEWID(), 'usr-888', 'tour-101', 'quest-201', 'cnt-001-secret-audio',
            DATEADD(HOUR, -2, SYSUTCDATETIME()), 'QUEST_COMPLETED');

IF NOT EXISTS (SELECT 1 FROM dbo.processed_checkins WHERE check_in_id = 'chk-9999')
    INSERT INTO dbo.processed_checkins
        (check_in_id, idempotency_key, user_id, tour_id, quest_id, response_json, created_at)
    VALUES ('chk-9999', 'idem-seed-0001', 'usr-888', 'tour-101', 'quest-201',
            N'{"tourProgressPercent":25.0,"questStatus":"COMPLETED","unlockedContentIds":["cnt-001-secret-audio"],"isTourCompleted":false}',
            DATEADD(HOUR, -2, SYSUTCDATETIME()));

IF NOT EXISTS (SELECT 1 FROM dbo.experience_history WHERE user_id = 'usr-888' AND title = N'Hoàn thành nhiệm vụ quest-201')
    INSERT INTO dbo.experience_history
        (id, user_id, tour_id, quest_id, event_type, title, detail, created_at)
    VALUES (NEWID(), 'usr-888', 'tour-101', 'quest-201', 'CHECKIN_COMPLETED',
            N'Hoàn thành nhiệm vụ quest-201',
            N'Check-in tại poi-001 đã được xác thực, nhận 50 điểm.',
            DATEADD(HOUR, -2, SYSUTCDATETIME()));

IF NOT EXISTS (SELECT 1 FROM dbo.experience_history WHERE user_id = 'usr-888' AND title = N'Mở khóa nội dung mới: cnt-001-secret-audio')
    INSERT INTO dbo.experience_history
        (id, user_id, tour_id, quest_id, event_type, title, detail, created_at)
    VALUES (NEWID(), 'usr-888', 'tour-101', 'quest-201', 'CONTENT_UNLOCKED',
            N'Mở khóa nội dung mới: cnt-001-secret-audio',
            N'Nội dung được mở khóa nhờ hoàn thành nhiệm vụ quest-201.',
            DATEADD(HOUR, -2, SYSUTCDATETIME()));
GO

PRINT N'Đã seed xong dữ liệu mẫu cho heritage_progress.';
GO
