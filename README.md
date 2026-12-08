# HeritageQuest
Phần tích hợp của nhóm 4. Hợp đồng gốc ở [docs/API_CONTRACT_V1.md](docs/API_CONTRACT_V1.md).

## Khởi động từ checkout mới
Cần Docker Desktop chạy Linux containers và PowerShell. Từ thư mục dự án chạy:

```powershell
./scripts/setup.ps1
docker compose up -d
docker compose logs db-init
```

Chỉ chạy setup khi chưa có .env. Compose lưu SQL Server trong volume heritage-data và khởi tạo HQ_POIContent, HQ_TourQuest, HQ_CheckIn, HQ_Progress, HQ_Reward. DB init có thể chạy lại trên volume cũ. Giữ .env tương ứng với volume. Dừng bằng `docker compose down`.

Xem [các điểm contract cần chốt](docs/contract-issues.md), [giả định](docs/assumptions.md) và [bàn giao liên service](docs/blockers.md).
