IF SUSER_ID('hq_poi') IS NULL CREATE LOGIN hq_poi WITH PASSWORD = '$(PoiPassword)';
GO
USE HQ_POIContent;
GO
IF USER_ID('hq_poi') IS NULL CREATE USER hq_poi FOR LOGIN hq_poi;
IF OBJECT_ID('dbo.Pois') IS NULL
CREATE TABLE dbo.Pois (
    poiId varchar(64) COLLATE Latin1_General_100_BIN2 PRIMARY KEY,
    ownerId varchar(128) COLLATE Latin1_General_100_BIN2 NOT NULL,
    name nvarchar(120) NOT NULL,
    description nvarchar(1200) NOT NULL,
    latitude float NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude float NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    geofenceRadius int NOT NULL CHECK (geofenceRadius BETWEEN 1 AND 5000),
    status varchar(10) NOT NULL CHECK (status IN ('ACTIVE','INACTIVE')),
    contentId varchar(64) NULL,
    story nvarchar(3000) NULL,
    revision int NOT NULL DEFAULT 1
);
GRANT SELECT, INSERT, UPDATE ON dbo.Pois TO hq_poi;
GO
-- Keep reads on the new tables. The two original columns are migration sources only.
IF COL_LENGTH('dbo.Pois','hidden') IS NULL ALTER TABLE dbo.Pois ADD hidden bit NOT NULL DEFAULT 0;
IF OBJECT_ID('dbo.POIContents') IS NULL
CREATE TABLE dbo.POIContents (
    poiId varchar(64) COLLATE Latin1_General_100_BIN2 PRIMARY KEY REFERENCES dbo.Pois,
    contentId varchar(64) COLLATE Latin1_General_100_BIN2 NOT NULL UNIQUE,
    story nvarchar(3000) NOT NULL
);
IF OBJECT_ID('dbo.POIImages') IS NULL
CREATE TABLE dbo.POIImages (
    poiId varchar(64) COLLATE Latin1_General_100_BIN2 PRIMARY KEY REFERENCES dbo.Pois,
    imageUrl nvarchar(1000) NOT NULL
);
GRANT SELECT,INSERT,UPDATE ON dbo.POIContents TO hq_poi;
GRANT SELECT,INSERT,UPDATE,DELETE ON dbo.POIImages TO hq_poi;
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.Pois') AND name='IX_pois_visible')
    CREATE INDEX IX_pois_visible ON dbo.Pois(hidden,status) INCLUDE (name);
GO
INSERT dbo.Pois(poiId,ownerId,name,description,latitude,longitude,geofenceRadius,status,contentId,story)
SELECT id,'hq-curator',title,intro,lat,lon,50,state,content,story
FROM (VALUES
 ('poi-001',N'Khuê Văn Các',N'Tìm ô cửa tròn trên lầu gác và quan sát những tia gỗ tỏa ra từ tâm.',21.0278,105.8355,'ACTIVE','cnt-001-secret-audio',N'Hãy nhìn từ chân gác lên. Bốn trụ vuông đỡ tầng lầu có những ô cửa tròn. Nếu đứng chính giữa lối đi, bạn có thể thấy các mái ngói và cửa sổ xếp thành một bố cục đối xứng.'),
 ('poi-002',N'Nhà bia Tiến sĩ',N'Quan sát các tấm bia đá từ lối đi và giữ khoảng cách với hiện vật.',21.0281,105.8352,'ACTIVE','cnt-002-audio-bia-tien-si',N'Tìm hình rùa ở chân bia. Thử so sánh đường nét trên mai và đầu của hai con rùa ở hai hàng khác nhau. Bạn nhận thấy điểm gì riêng ở từng cách chạm khắc?'),
 ('poi-003',N'Văn Miếu Môn',N'Dừng trước cổng để quan sát lối đi chính và hai lối phụ.',21.0268,105.8356,'ACTIVE','cnt-003-anh-van-mieu-xua',N'Đứng lùi vài bước để thấy trọn vòm cổng. Hãy thử hình dung con đường phía trước khi chưa có xe cộ và những tòa nhà cao tầng.'),
 ('poi-004',N'Khu Thái Học',N'Khép lại hành trình Văn Miếu ở sân nhà Thái Học.',21.0293,105.8353,'ACTIVE','cnt-004-audio-khu-thai-hoc',N'Chọn một chi tiết gỗ trên mái nhà rồi nhìn lại khoảng sân. Nếu kể lại hành trình cho một người bạn, bạn sẽ bắt đầu từ hình ảnh nào?'),
 ('poi-011',N'Điện Kính Thiên',N'Tìm hình rồng trên thềm đá.',21.0364,105.8400,'ACTIVE','cnt-011-audio-dien-kinh-thien',N'Quan sát đường cong của thân rồng từ dưới bậc thềm lên trên. Chú ý nhịp lặp lại của những vảy đá.'),
 ('poi-012',N'Cột cờ Hà Nội',N'Quan sát cột cờ từ khoảng sân rộng.',21.0325,105.8394,'ACTIVE','cnt-012-anh-cot-co-ha-noi',N'Nhìn dọc từ chân đế tới đỉnh cột cờ. Hãy thử đếm những tầng đế và nhận ra sự thay đổi về hình khối.'),
 ('poi-013',N'Hậu Lâu',N'Điểm cuối hành trình Hoàng thành.',21.0384,105.8403,'ACTIVE','cnt-013-audio-hau-lau',N'Tìm một góc nhìn bao quát được cả mái lầu và hàng cây. So sánh những ô cửa ở hai tầng.'),
 ('poi-021',N'Chùa Một Cột',N'Ngắm ngôi chùa từ mép hồ.',21.0359,105.8336,'ACTIVE','cnt-021-audio-chua-mot-cot',N'Hãy thử nhìn bóng mái chùa trên mặt nước rồi nhìn lại cột trụ. Hình dáng ấy gợi cho bạn loài hoa nào?'),
 ('poi-022',N'Tháp đá',N'Tìm chi tiết chạm khắc trên tháp.',21.0362,105.8341,'ACTIVE','cnt-022-anh-thap-da',N'Quan sát cách ánh sáng tạo bóng trên mặt đá. Chọn một hoa văn bạn có thể vẽ lại sau chuyến đi.'),
 ('poi-maintenance',N'Điểm bảo trì',N'Tạm dừng đón khách.',21.0278,105.8355,'INACTIVE',NULL,NULL)
) s(id,title,intro,lat,lon,state,content,story)
WHERE NOT EXISTS(SELECT 1 FROM dbo.Pois p WHERE p.poiId=s.id COLLATE Latin1_General_100_BIN2);
GO
-- Move only untouched demo coordinates to OpenStreetMap reference points.
UPDATE p SET latitude=s.lat, longitude=s.lon
FROM dbo.Pois p JOIN (VALUES
 ('poi-001',21.0278,105.8355,21.0285866,105.8358909),
 ('poi-002',21.0281,105.8352,21.0287027,105.8361855),
 ('poi-003',21.0268,105.8356,21.0276318,105.8355102),
 ('poi-004',21.0293,105.8353,21.0296363,105.8361363)
) s(id,oldLat,oldLon,lat,lon) ON s.id COLLATE Latin1_General_100_BIN2=p.poiId
WHERE p.revision=1 AND p.ownerId='hq-curator' AND p.latitude=s.oldLat AND p.longitude=s.oldLon;
INSERT dbo.POIContents(poiId,contentId,story)
SELECT p.poiId,p.contentId,p.story FROM dbo.Pois p
WHERE p.contentId IS NOT NULL AND p.story IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM dbo.POIContents c WHERE c.poiId=p.poiId);
GO
INSERT dbo.POIImages(poiId,imageUrl)
SELECT p.poiId,'/images/'+p.poiId+'.jpg' FROM dbo.Pois p
WHERE p.revision=1 AND p.ownerId='hq-curator'
  AND p.poiId IN ('poi-001','poi-002','poi-003','poi-004','poi-011','poi-012','poi-021')
  AND NOT EXISTS (SELECT 1 FROM dbo.POIImages i WHERE i.poiId=p.poiId);
GO
