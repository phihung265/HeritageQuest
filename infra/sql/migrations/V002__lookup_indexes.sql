-- Re-runnable after a failed deployment. No cross-database foreign keys.
USE HQ_Auth;
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.Sessions') AND name='IX_session_owner')
    CREATE INDEX IX_session_owner ON dbo.Sessions(userId) INCLUDE (expiresAt);
GO
USE HQ_TourQuest;
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.TourParticipants') AND name='IX_user_tours')
    CREATE INDEX IX_user_tours ON dbo.TourParticipants(userId,tourId);
GO
USE HQ_CheckIn;
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.CheckIns') AND name='IX_checkin_delivery')
    CREATE INDEX IX_checkin_delivery ON dbo.CheckIns(syncState,nextTry) INCLUDE (tries);
GO
