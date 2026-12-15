# 03 – Kiến trúc, SOLID, design pattern, phân trang, tối ưu query

## 1. Tổng quan: modular monolith

Một ứng dụng Spring Boot, chia thành các **module nghiệp vụ** độc lập. Chọn kiểu này vì một cửa hàng nhỏ không cần microservice, nhưng ranh giới module rõ để sau này tách được và để code dễ hiểu.

Module: `auth`, `employee`, `customer`, `ticket`, `attendance`, `expense`, `payroll`, `cashbook`, `inventory` (sau), `report`, `notification`, `file`, `audit`, `settings`. Phần dùng chung nằm trong `common`.

### Cấu trúc package

```
com.repairbook
├── common/                 # lỗi chuẩn, phân trang, tiền, thời gian, event, bảo mật chung
│   ├── error/  paging/  money/  time/  event/  security/
├── ticket/                 # ví dụ một module
│   ├── api/                # TicketController, request/response DTO
│   ├── application/        # TicketService (use case), TicketQueryService
│   ├── domain/             # Ticket (entity), TicketStatus + state, TicketCompletedEvent
│   └── infrastructure/     # TicketRepository (Spring Data), TicketSpecifications, mapper
├── payroll/
│   ├── api/ application/ domain/ infrastructure/
│   └── domain/strategy/    # PayStrategy, MonthlyPayStrategy, DailyPayStrategy, HourlyPayStrategy
└── ...
```

### Quy tắc phụ thuộc (ép bằng ArchUnit)
- `api` → `application` → `domain`; `infrastructure` cài đặt interface của `domain`/`application`.
- `domain` không import `org.springframework.web`, không import `api`.
- Module A không dùng `infrastructure` (repository) của module B; gọi qua service/interface công khai của B hoặc lắng nghe event.
- Controller không gọi repository trực tiếp.

## 2. SOLID áp dụng cụ thể

| Nguyên tắc | Áp dụng trong dự án |
|---|---|
| **S** – một trách nhiệm | `PayrollService` điều phối; `PayrollCalculator` tính toán; `PayslipRepository` lưu; `PayslipExcelExporter` xuất file. Controller chỉ lo HTTP |
| **O** – mở/đóng | Thêm kiểu lương mới = thêm một `PayStrategy`, đăng ký vào `PayStrategyRegistry`, không sửa `PayrollCalculator`. Tương tự thêm định dạng xuất mới = thêm `Exporter` |
| **L** – thay thế | Mọi `PayStrategy` tuân cùng hợp đồng (đầu vào hợp lệ → số tiền không âm, làm tròn đồng); có test hợp đồng chạy chung cho cả ba strategy. `LocalFileStorage` và `S3FileStorage` thay nhau được |
| **I** – interface nhỏ | `FileStorage` (lưu/đọc/xóa), `EventPublisher` (publish), `CacheStore` (get/put/evict), `NotificationSender` (send). Không tạo interface "thần thánh" nhiều phương thức |
| **D** – đảo phụ thuộc | Service chỉ biết interface; Spring chọn bản cài đặt bằng `@ConditionalOnProperty`/profile (local↔S3, in-memory↔Redis, in-process↔Kafka) |

## 3. Design pattern và lý do dùng

| Pattern | Dùng ở đâu | Vì sao |
|---|---|---|
| **Strategy** | `PayStrategy` (Monthly/Daily/Hourly); `OvertimePolicy` | Ba cách tính lương khác nhau, sẽ còn thêm |
| **Factory/Registry** | `PayStrategyRegistry` chọn strategy theo `pay_type` | Tránh `if/else` dài, tuân thủ O |
| **State** | Trạng thái phiếu (`TicketStatus`), hoàn ứng, kỳ lương: mỗi trạng thái biết các bước chuyển hợp lệ | Chặn chuyển trạng thái sai ngay trong domain |
| **Observer / Domain Event** | `TicketCompletedEvent`, `ExpenseApprovedEvent`, `PayrollLockedEvent`… → thông báo, nhật ký, hoa hồng | Tách logic phụ khỏi luồng chính, sẵn sàng chuyển sang Kafka |
| **Template Method** | `AbstractExcelExporter` (khung: header → stream từng trang dữ liệu → định dạng); lớp con cho phiếu, công, lương, sổ quỹ | Dùng chung phần khung xuất Excel |
| **Adapter** | `LocalFileStorage`, `S3FileStorage` cho `FileStorage`; `InProcessEventPublisher`, `OutboxKafkaEventPublisher` | Che giấu hạ tầng bên ngoài |
| **Decorator** | `CachingCatalogQueryService` bọc `CatalogQueryService` | Thêm cache mà không sửa logic gốc |
| **Specification** | `TicketSpecifications`, `CustomerSpecifications` cho bộ lọc động | Lọc nhiều điều kiện, kết hợp được, dễ test |
| **Builder** | Dựng `Payslip` và các dòng lương; dựng tài liệu báo cáo | Đối tượng nhiều trường, đảm bảo hợp lệ khi tạo |
| **Outbox** | Bảng `outbox_events` ghi cùng giao dịch với dữ liệu nghiệp vụ | Không mất/gửi trùng event khi dùng Kafka |

Không dùng pattern nếu không có dòng nào ở bảng trên biện minh cho nó.

### Phác thảo Strategy tính lương

```java
public interface PayStrategy {
    PayType supports();                                   // MONTHLY | DAILY | HOURLY
    PayResult calculate(PayInput input);                  // thuần hàm, không đụng DB
}

public record PayInput(
        long rateAmount,            // đồng: lương tháng / đơn giá ngày / đơn giá giờ
        int regularMinutes,         // tổng phút trong ca chuẩn
        int paidOvertimeMinutes,    // tổng phút làm thêm đã quyết định PAID
        BigDecimal overtimeMultiplier,
        int standardWorkdays) {}   // công chuẩn của kỳ (đã gồm ghi đè riêng từng người nếu có)

public record PayResult(long baseAmount, long extraDaysAmount, long overtimeAmount) {}

@Component
public class PayStrategyRegistry {
    private final Map<PayType, PayStrategy> strategies;
    public PayStrategyRegistry(List<PayStrategy> list) {
        this.strategies = list.stream().collect(toMap(PayStrategy::supports, identity()));
    }
    public PayStrategy of(PayType type) { return strategies.get(type); }
}
```

Chiến lược là **hàm thuần** (đầu vào → đầu ra), nên test không cần Spring hay database.

## 4. Sự kiện (event) và Outbox

```java
public interface DomainEvent { UUID id(); Instant occurredAt(); String type(); }
public interface EventPublisher { void publish(DomainEvent event); }
```
- Mặc định `InProcessEventPublisher` dùng `ApplicationEventPublisher`; listener xử lý sau commit (`@TransactionalEventListener(AFTER_COMMIT)`), việc nặng chạy `@Async`.
- Khi bật profile `kafka`: `OutboxKafkaEventPublisher` chỉ **ghi `outbox_events`** trong cùng giao dịch; job định kỳ đọc dòng `published_at IS NULL`, gửi Kafka rồi đánh dấu. Consumer lưu `event_id` đã xử lý (bảng/khóa) để **idempotent**.

## 5. Giao dịch và đồng thời
- Giao dịch ở tầng `application` (`@Transactional`); truy vấn thuần đọc dùng `readOnly = true`.
- **Optimistic locking** (`@Version`) cho phiếu, hoàn ứng, bản ghi công; xung đột trả `409 Conflict` kèm gợi ý tải lại.
- **Unique constraint** là hàng rào cuối: `(employee_id, work_date)` cho công, `(year, month)` cho kỳ lương, `(period_id, employee_id)` cho phiếu lương.
- Chốt lương dùng **PostgreSQL advisory lock** theo kỳ (hoặc `SELECT … FOR UPDATE` trên dòng kỳ lương) để không chốt đồng thời hai lần.
- Duyệt hoàn ứng: chỉ chuyển từ `SUBMITTED`; gọi lại khi đã `APPROVED` trả kết quả cũ, không cộng thêm (idempotent).

## 6. Xử lý lỗi
- Chuẩn **RFC 7807** (`ProblemDetail`) cho mọi lỗi: `type`, `title`, `status`, `detail`, `code` (mã lỗi máy đọc được, ví dụ `PAYROLL_PERIOD_LOCKED`), `errors[]` cho lỗi từng trường.
- `@RestControllerAdvice` duy nhất ở `common/error`; ngoại lệ nghiệp vụ kế thừa `BusinessException(code, message)`.
- Thông báo lỗi trả cho người dùng bằng tiếng Việt, không lộ stack trace/SQL.

## 7. Phân trang

### Offset (mặc định) cho danh sách vừa và nhỏ
Request: `?page=0&size=20&sort=createdAt,desc` (`size` tối đa 100, `sort` thuộc whitelist).

```json
{
  "items": [ ... ],
  "page": 0,
  "size": 20,
  "totalItems": 1234,
  "totalPages": 62
}
```
Dùng cho: khách hàng, nhân viên, phiếu sửa chữa, hoàn ứng, vật tư.

### Keyset / cursor cho danh sách lớn, tăng liên tục
Request: `?limit=50&cursor=<opaque>`; cursor mã hóa `(sort_key, id)` của dòng cuối.

```json
{ "items": [ ... ], "nextCursor": "eyJ0IjoiMjAyNi0xMi0xNVQwMTozMCIsImlkIjoxMjM0fQ", "hasMore": true }
```
Truy vấn dạng `WHERE (occurred_at, id) < (:t, :id) ORDER BY occurred_at DESC, id DESC LIMIT :limit+1` (khớp index `(occurred_at DESC, id DESC)`). Không `COUNT(*)`.
Dùng cho: `audit_logs`, `cash_transactions`, `notifications`, `attendance_records` khi xem toàn bộ.

### Triển khai
- `common/paging`: `PageRequestParams`, `PageResponse<T>`, `CursorRequest`, `CursorResponse<T>`, `SortWhitelist`.
- Tổng số (`totalItems`) có thể bỏ qua (`?withTotal=false`) với bảng rất lớn.

## 8. Quy tắc tối ưu truy vấn

1. `spring.jpa.open-in-view=false`; quan hệ mặc định `LAZY`; `hibernate.default_batch_fetch_size=50`.
2. **Danh sách dùng DTO projection** (interface projection hoặc constructor expression), chỉ chọn cột cần cho màn hình. Chi tiết một bản ghi mới load entity.
3. Tránh **N+1**: nạp quan hệ bằng `@EntityGraph`/`join fetch` có chủ đích; kiểm chứng bằng test đếm query (Hibernate Statistics) với ngưỡng cụ thể.
4. **Báo cáo bằng SQL**: `GROUP BY`, `SUM(...) FILTER (WHERE ...)`, window function; không lặp query trong vòng for.
5. **Index theo truy vấn thực tế** (xem `docs/04`): cột lọc bằng `=` trước, cột sắp xếp/khoảng sau; dùng **partial index** cho trạng thái hiếm (`status='PENDING'`); `pg_trgm` GIN cho tìm tên/số điện thoại.
6. **Không dùng hàm trên cột đã index** trong `WHERE` (ví dụ `date(created_at)`); dùng khoảng `>= :from AND < :to`.
7. Ghi nhiều dòng: `saveAll` + `hibernate.jdbc.batch_size`, hoặc `JdbcTemplate.batchUpdate`.
8. Xuất Excel lớn: đọc theo cursor/stream (`fetchSize`), ghi bằng `SXSSFWorkbook`; không nạp toàn bộ vào bộ nhớ.
9. Mỗi truy vấn mới: chạy `EXPLAIN (ANALYZE, BUFFERS)` trên dữ liệu seed lớn (`deploy/seed`), mục tiêu: dùng Index Scan/Bitmap Scan, không Seq Scan trên bảng lớn.
10. Bật log truy vấn chậm (`log_min_duration_statement`) ở môi trường dev.

## 9. Cache (khi bật)
- `@Cacheable` qua `CacheStore`/Spring Cache; key có tiền tố module; TTL ngắn cho tổng hợp (30–60 giây).
- Xóa cache khi dữ liệu đổi (event hoặc `@CacheEvict`). Không cache dữ liệu theo từng người dùng nếu chưa đưa user vào key.

## 10. Bảo mật
- Access token 15 phút, refresh token xoay vòng (mỗi lần dùng cấp token mới, token cũ vô hiệu); lưu hash refresh token.
- Phân quyền theo vai trò ở `SecurityFilterChain` (thô) và **kiểm tra quyền sở hữu ở service** (tinh): nhân viên chỉ thao tác dữ liệu có `employee_id` = mình.
- Giới hạn tần suất đăng nhập; khóa tạm sau nhiều lần sai.
- Upload: whitelist `image/jpeg|png|webp`, tối đa 10 MB/ảnh, kiểm tra magic bytes, lưu theo khóa ngẫu nhiên, tải ảnh qua endpoint có kiểm quyền (hoặc URL ký thời hạn ngắn), tạo ảnh thu nhỏ cho danh sách.
- CORS chỉ cho origin của web; bật security header qua Nginx.

## 11. Kiến trúc web

```
web/src
├── app/            # router, providers (QueryClient, Theme, Auth), layout
├── api/            # axios instance, interceptor refresh token, kiểu lỗi chuẩn
├── features/
│   ├── auth/  employee/  customer/  ticket/  attendance/
│   ├── expense/  payroll/  cashbook/  report/  notification/
│   │   ├── api.ts          # hàm gọi API của feature
│   │   ├── hooks.ts        # useTickets, useCreateTicket... (TanStack Query)
│   │   ├── schemas.ts      # Zod
│   │   ├── components/     # form, bảng, dialog
│   │   └── pages/
├── shared/         # component chung (DataTable server-side, MoneyText, ConfirmDialog, ImageUploader)
└── lib/            # format tiền/ngày, helper
```

- Bảng dữ liệu: `DataTable` dùng chung, phân trang/sắp xếp/lọc **ở server**, trạng thái trong URL query để chia sẻ/refresh không mất bộ lọc.
- Query key chuẩn hóa `[feature, 'list', params]`; sau mutation `invalidateQueries` đúng key.
- Realtime: `useNotifications()` nối STOMP, khi có sự kiện thì cập nhật số chưa đọc và `invalidate` các query liên quan.
- Phân quyền giao diện: ẩn/hiện menu và nút theo vai trò (chỉ là tiện lợi; bảo mật thật ở backend).
