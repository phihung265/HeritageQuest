USE HQ_TourQuest;
GO
INSERT INTO dbo.Tours(tourId,name)
SELECT id,title FROM (VALUES ('tour-101',N'Văn Miếu – Quốc Tử Giám'),
 ('tour-102',N'Hoàng thành Thăng Long'),('tour-103',N'Chùa Một Cột')) s(id,title)
WHERE NOT EXISTS (SELECT 1 FROM dbo.Tours t WHERE t.tourId=s.id COLLATE Latin1_General_100_BIN2);

INSERT dbo.Quests(questId,tourId,poiId,questOrder,expectedPoints)
SELECT * FROM (VALUES
 ('quest-201','tour-101','poi-001',1,50), ('quest-202','tour-101','poi-002',2,40),
 ('quest-203','tour-101','poi-003',3,40), ('quest-204','tour-101','poi-004',4,50),
 ('quest-211','tour-102','poi-011',1,50), ('quest-212','tour-102','poi-012',2,40),
 ('quest-213','tour-102','poi-013',3,50), ('quest-221','tour-103','poi-021',1,50),
 ('quest-222','tour-103','poi-022',2,40)) s(id,tour,poi,seq,points)
WHERE NOT EXISTS (SELECT 1 FROM dbo.Quests q WHERE q.questId=s.id COLLATE Latin1_General_100_BIN2);
IF NOT EXISTS (SELECT 1 FROM dbo.TourParticipants WHERE tourId='tour-101' AND userId='usr-888')
    INSERT dbo.TourParticipants(tourId,userId) VALUES ('tour-101','usr-888');
GO
