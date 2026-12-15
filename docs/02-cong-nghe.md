# 02 – Công cụ và công nghệ áp dụng

Nguyên tắc: **dùng khi bài toán cần, có lý do ghi rõ, và có bản thay thế đơn giản khi tắt**. Phiên bản: dùng bản ổn định mới nhất lúc khởi tạo dự án và **ghim phiên bản cụ thể** trong `pom.xml`/`package.json`.

## 1. Bắt buộc (có từ đầu)

### Backend
| Công cụ | Vai trò |
|---|---|
| Java 21, Spring Boot, Maven | Nền tảng backend |
| Spring Web, Validation | REST API, kiểm tra dữ liệu đầu vào |
| Spring Data JPA (Hibernate) | CRUD, quan hệ, `Specification` cho bộ lọc động |
| `JdbcTemplate` (hoặc jOOQ nếu cần) | Truy vấn báo cáo/tổng hợp nặng bằng SQL |
| PostgreSQL | Cơ sở dữ liệu chính; extension `pg_trgm` cho tìm kiếm |
| Flyway | Quản lý migration schema |
| Spring Security + JWT | Xác thực, phân quyền theo vai trò |
| MapStruct | Map entity ↔ DTO không viết tay |
| springdoc-openapi | Sinh tài liệu API (Swagger UI) |
| Apache POI (SXSSF) | Xuất/nhập Excel, xuất dữ liệu lớn dạng streaming |
| OpenPDF hoặc PDFBox | Xuất biên nhận/phiếu lương PDF |
| Spring Boot Actuator | Health check, metrics cơ bản |
| JUnit 5, Mockito, Testcontainers, ArchUnit | Test logic, test với PostgreSQL thật, ép quy tắc kiến trúc |

### Web
| Công cụ | Vai trò |
|---|---|
| React + TypeScript + Vite | Giao diện |
| React Router | Điều hướng, bảo vệ route theo vai trò |
| TanStack Query | Dữ liệu từ server, cache, phân trang |
| React Hook Form + Zod | Form và kiểm tra dữ liệu |
| MUI (Material UI) | Bộ component giao diện, bảng, form |
| Axios | Gọi API, gắn token, tự refresh |
| Recharts | Biểu đồ dashboard |
| Vitest + Testing Library | Test component/hook |

### Hạ tầng
| Công cụ | Vai trò |
|---|---|
| Docker, Docker Compose | Chạy PostgreSQL và toàn bộ hệ thống bằng một lệnh |
| GitHub Actions | CI: build, test backend và web |
| Nginx | Phục vụ web build, proxy API (khi triển khai) |

## 2. Có điều kiện (làm ở lát cắt được ghi trong lộ trình)

| Công cụ | Dùng để làm gì trong dự án | Điều kiện dùng |
|---|---|---|
| **WebSocket (STOMP)** | Thông báo realtime: được gán phiếu, hoàn ứng chờ duyệt/được duyệt, bổ sung công | **Nên dùng.** Quản lý cần thấy hoàn ứng và yêu cầu công ngay khi nhân viên gửi |
| **Redis** | (1) Lưu refresh token/blacklist đăng xuất, (2) giới hạn tần suất đăng nhập, (3) cache cấu hình và danh mục ít đổi, (4) khóa phân tán nếu chạy nhiều instance | Bật bằng profile `redis`. Mặc định dùng bản in-memory (Caffeine) |
| **Kafka** | Kênh sự kiện bất đồng bộ cho thông báo, nhật ký, xuất Excel lớn, tính hoa hồng sau khi phiếu hoàn thành | Bật bằng profile `kafka` + **outbox**. Mặc định dùng event bus trong tiến trình |
| **MinIO/S3** | Lưu ảnh hóa đơn khi triển khai thật | Mặc định lưu thư mục local qua `FileStorage`; đổi sang S3/MinIO bằng cấu hình |
| **Firebase Cloud Messaging** | Push thông báo xuống app Flutter | Làm cùng lát cắt Flutter |
| **Flutter** | App cho thợ: chấm công, xem phiếu, gửi hoàn ứng chụp ảnh hóa đơn | Sau khi web chạy ổn |

## 3. Quyết định dùng Kafka, Redis, WebSocket

Đây là phần dễ làm quá tay. Quy tắc: **chỉ thêm hạ tầng khi chứng minh được lợi ích, và luôn có chế độ tắt để hệ thống vẫn chạy.**

### WebSocket (STOMP) – dùng
- Bài toán thật: quản lý cần biết ngay có hoàn ứng/yêu cầu công mới, thợ cần biết có phiếu mới giao.
- Xác thực JWT khi `CONNECT`; kênh riêng từng người `/user/queue/notifications`.
- Thông báo **luôn lưu DB trước**, WebSocket chỉ là đường đẩy nhanh. Mất kết nối vẫn không mất thông báo.

### Redis – dùng có chọn lọc
- Một cửa hàng nhỏ **không cần Redis để chạy đúng**. Nó có ích cho: refresh token (thu hồi tức thì), rate limit đăng nhập, cache.
- Thiết kế qua interface (`TokenStore`, `CacheStore`, `RateLimiter`), có hai bản cài đặt: in-memory và Redis. Chọn bằng `app.redis.enabled`.
- **Không** dùng Redis để lưu dữ liệu nghiệp vụ gốc. PostgreSQL là nguồn sự thật.
- Cache chỉ cho dữ liệu đọc nhiều, ít đổi (cấu hình, danh mục vật tư, tổng hợp dashboard TTL ngắn), phải có cách xóa cache khi dữ liệu đổi.

### Kafka – dùng như tùy chọn có lý do
- Nói thẳng: với một cửa hàng, **Kafka không bắt buộc**. Việc không đồng bộ vẫn làm được bằng event trong tiến trình + `@Async`.
- Lý do hợp lý để thêm: tách xử lý nặng/phụ ra khỏi luồng chính (ghi nhật ký, tạo thông báo, xuất Excel lớn, tính hoa hồng), đồng thời học cách thiết kế hệ thống hướng sự kiện đúng cách.
- Thiết kế: nghiệp vụ phát **domain event** qua `EventPublisher`. Bản `InProcessEventPublisher` (mặc định) và bản `OutboxKafkaEventPublisher` (ghi bảng `outbox_events` cùng giao dịch, một job đẩy lên Kafka). Consumer phải **idempotent**.
- Topic dự kiến: `repairbook.ticket.events`, `repairbook.expense.events`, `repairbook.payroll.events`, `repairbook.attendance.events`.
- Khi viết lên CV, mô tả đúng mức triển khai (ví dụ "event-driven với outbox pattern, Kafka bật bằng profile"), không nói quá.

## 4. Docker Compose (profile)

```
docker compose up                         # postgres + backend + web
docker compose --profile redis up         # thêm redis
docker compose --profile kafka up         # thêm kafka (KRaft, không cần zookeeper)
docker compose --profile storage up       # thêm minio
```

Tất cả cấu hình bí mật (mật khẩu DB, khóa JWT) lấy từ biến môi trường / file `.env` (không commit).

## 5. Thư viện web chi tiết (gợi ý)
`@tanstack/react-query`, `react-router-dom`, `react-hook-form`, `zod`, `@hookform/resolvers`, `axios`, `@mui/material`, `@mui/x-data-grid` (bảng phân trang server-side), `@mui/x-date-pickers`, `dayjs`, `recharts`, `@stomp/stompjs`, `vitest`, `@testing-library/react`.

## 6. Flutter (giai đoạn sau)
`flutter_riverpod`, `dio`, `go_router`, `freezed`/`json_serializable`, `flutter_secure_storage`, `image_picker`, `firebase_messaging`, `isar` hoặc `drift` (lưu nháp offline). Chỉ làm các luồng của thợ: đăng nhập, chấm công, phiếu được gán, gửi hoàn ứng kèm ảnh, xem phiếu lương, thông báo.
