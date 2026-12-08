USE HQ_CheckIn;
SET NOCOUNT ON;
BEGIN TRANSACTION;
DECLARE @user nvarchar(128) = CONVERT(nvarchar(36),NEWID()), @key uniqueidentifier=NEWID();
INSERT dbo.CheckIns(checkInId,userId,tourId,questId,poiId,verifiedAt,earnedPoints)
VALUES(NEWID(),@user,'tour','quest','poi',SYSUTCDATETIME(),5);
BEGIN TRY
  INSERT dbo.CheckIns(checkInId,userId,tourId,questId,poiId,verifiedAt,earnedPoints)
  VALUES(NEWID(),@user,'tour','quest','poi',SYSUTCDATETIME(),5);
  THROW 51001, 'Missing uniqueness on user/tour/quest', 1;
END TRY
BEGIN CATCH
  IF ERROR_NUMBER() NOT IN (2601,2627) THROW;
END CATCH;
INSERT dbo.CheckInAttempts(userId,requestKey,payloadHash,httpStatus,response) VALUES(@user,@key,'x',201,'{}');
BEGIN TRY
  INSERT dbo.CheckInAttempts(userId,requestKey,payloadHash,httpStatus,response) VALUES(@user,@key,'x',201,'{}');
  THROW 51002, 'Missing uniqueness on user/requestKey', 1;
END TRY
BEGIN CATCH
  IF ERROR_NUMBER() NOT IN (2601,2627) THROW;
END CATCH;
ROLLBACK;
PRINT 'PASS both unique constraints';
