# RepairBook – Quản lý cửa hàng sửa chữa điện lạnh

Hệ thống quản lý cho cửa hàng dịch vụ sửa điện lạnh: **phiếu sửa chữa, chấm công, tính lương, hoàn ứng chi tiêu của nhân viên, mua vật tư, sổ thu chi, báo cáo và Excel**.

Mục đích dự án: sản phẩm hoàn thiện theo hướng lát cắt dọc (mỗi lát cắt gồm database → backend → web chạy được). Công nghệ chỉ thêm khi bài toán cần.

## Bộ tài liệu

| File | Nội dung | Đọc khi |
|---|---|---|
| `AGENTS.md` | Quy tắc bắt buộc cho AI agent (kiến trúc, SOLID, query, phân trang, test) | Luôn nạp trước mỗi phiên làm việc |
| `docs/01-chuc-nang.md` | Mô tả chức năng, vai trò, quy tắc nghiệp vụ, công thức lương | Trước khi làm bất kỳ chức năng nào |
| `docs/02-cong-nghe.md` | Công cụ áp dụng, khi nào dùng/không dùng Kafka, Redis, WebSocket | Khi chọn thư viện hoặc thêm hạ tầng |
| `docs/03-kien-truc.md` | Cấu trúc package, SOLID, design pattern, phân trang, tối ưu query | Khi viết code |
| `docs/04-co-so-du-lieu.md` | Bảng, cột, ràng buộc, index | Khi viết migration/entity |
| `docs/05-api.md` | Quy ước và danh sách API | Khi viết controller/frontend |
| `docs/06-lo-trinh.md` | Các lát cắt (backend + frontend song song), tiêu chí hoàn thành | Khi bắt đầu mỗi giai đoạn |

## Cấu trúc monorepo

```text
RepairBook/
├── AGENTS.md
├── docs/              # Tài liệu thiết kế và lộ trình
├── deploy/            # Docker Compose (PostgreSQL)
├── backend/           # Java 21 + Spring Boot + Maven Wrapper + Flyway
├── web/               # React + TypeScript + Vite + MUI
└── .github/workflows/ # CI (build + test backend và web)
```

## Yêu cầu môi trường (Windows)

- **Docker Desktop** (đang chạy) – cần cho PostgreSQL và test tích hợp Testcontainers.
- **JDK 21** (ví dụ `C:\Program Files\Java\jdk-21.0.11`).
- **Node.js 22+** (khuyến nghị Node 24) kèm `npm`.

### Cấu hình `JAVA_HOME` sang JDK 21 trên Windows

Nếu máy bạn đang trỏ `JAVA_HOME` tới JDK cũ hơn (ví dụ JDK 17), `mvnw.cmd` sẽ chạy theo `JAVA_HOME` đó và báo lỗi biên dịch Java 21.

- **Tạm thời trong phiên PowerShell hiện tại**:
  ```powershell
  $env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.11"
  $env:Path = "$env:JAVA_HOME\bin;$env:Path"
  ```
- **Cố định cho người dùng hiện tại** (mở lại terminal sau khi chạy):
  ```powershell
  setx JAVA_HOME "C:\Program Files\Java\jdk-21.0.11"
  ```

## Hướng dẫn chạy từng phần trên Windows (PowerShell)

### 1. Tạo file biến môi trường `.env` ở gốc repo

```powershell
Copy-Item .env.example .env
```

*(Chỉnh sửa mật khẩu trong `.env` nếu cần; `.env` đã được đưa vào `.gitignore`.)*

### 2. Khởi chạy PostgreSQL bằng Docker Compose (chạy từ gốc repo)

```powershell
docker compose --env-file .env -f deploy/docker-compose.yml up -d
docker compose --env-file .env -f deploy/docker-compose.yml ps
```

Dừng PostgreSQL khi không dùng:

```powershell
docker compose --env-file .env -f deploy/docker-compose.yml down
```

### 3. Chạy Backend (cổng `8080`)

Mở terminal PowerShell (đã trỏ `JAVA_HOME` tới JDK 21):

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Kiểm tra backend đã sẵn sàng:
- Health check: `http://localhost:8080/actuator/health` (trả `{"status":"UP"}`)
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Tài khoản chủ cửa hàng mặc định (môi trường `dev`, cấu hình qua `SEED_OWNER_USERNAME` / `SEED_OWNER_PASSWORD`): `owner` / `Owner@123456`

*(Nếu bạn đổi `POSTGRES_PASSWORD` trong `.env` khác giá trị mặc định `repairbook`, nhớ nạp biến môi trường `DB_PASSWORD` tương ứng trước khi chạy backend.)*

### 4. Chạy Web (cổng `5173`)

Mở terminal khác:

```powershell
cd web
npm install
npm run dev
```

Mở trình duyệt tại `http://localhost:5173`. Vite dev server tự proxy `/api` và `/actuator` sang `http://localhost:8080`.

## Cách chạy test

### Backend (Unit test + ArchUnit + Testcontainers)

> **Lưu ý quan trọng:** Hãy **bật Docker Desktop trước khi chạy test backend** vì test tích hợp sử dụng **Testcontainers** để khởi tạo container PostgreSQL thật và kiểm chứng Flyway.

```powershell
cd backend
.\mvnw.cmd test
```

### Web (Typecheck + Vitest + Build)

```powershell
cd web
npm run typecheck
npm test
npm run build
```
