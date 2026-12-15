# AGENTS.md – Quy tắc cho AI agent (RepairBook)

Đọc file này trước mỗi phiên. Nghiệp vụ nằm ở `docs/01-chuc-nang.md`. Nếu nghiệp vụ chưa rõ thì **ghi vào mục "Câu hỏi mở" của docs/01 và hỏi lại, không tự đoán**.

## 1. Cách làm việc
- Làm theo **lát cắt dọc** (`docs/06-lo-trinh.md`): mỗi lát gồm migration → entity/repository → service → controller → test → màn hình web. Xong lát nào phải chạy được lát đó.
- Mỗi lần chỉ làm **một lát cắt**, commit nhỏ, message theo dạng `feat(ticket): thêm API tạo phiếu`.
- Không thêm thư viện hoặc hạ tầng ngoài `docs/02-cong-nghe.md`. Kafka và Redis chỉ làm ở lát cắt được ghi rõ.
- Không sửa migration Flyway đã chạy; muốn đổi schema thì tạo migration mới.

## 2. Kiến trúc backend
- Java 21, Spring Boot, Maven, PostgreSQL, Flyway. **Modular monolith** theo module nghiệp vụ, package gốc `com.repairbook`.
- Mỗi module có 4 tầng: `api` (controller, request/response) → `application` (service/use case) → `domain` (entity, value object, quy tắc, event) → `infrastructure` (repository, adapter ngoài). Phụ thuộc chỉ đi một chiều xuống dưới; `domain` không phụ thuộc Spring Web.
- Controller chỉ nhận request, validate, gọi service, trả response. **Không có logic nghiệp vụ trong controller.**
- **Không trả entity ra API.** Dùng record DTO riêng cho request/response, map bằng MapStruct.
- Module khác chỉ gọi nhau qua interface/service công khai của module đó, không truy cập repository của module khác.
- Thêm test ArchUnit để ép các quy tắc phụ thuộc ở trên.

## 3. SOLID và design pattern
- **S**: mỗi class một lý do thay đổi (ví dụ `PayrollCalculator` tách khỏi `PayrollService`).
- **O**: thêm kiểu lương mới = thêm class `PayStrategy` mới, không sửa code cũ (Strategy + registry).
- **L**: mọi strategy thay thế được cho nhau, có test hợp đồng chung.
- **I**: interface nhỏ, đúng một vai trò (`FileStorage`, `EventPublisher`, `CacheStore`, `NotificationSender`).
- **D**: service phụ thuộc interface; bản cài đặt (local/S3, in-memory/Redis, in-process/Kafka) chọn bằng cấu hình.
- Chỉ dùng pattern khi có lý do ghi trong `docs/03-kien-truc.md` (Strategy, State, Observer/Domain Event, Template Method, Adapter, Decorator, Specification, Outbox). Không tạo class/pattern thừa.

## 4. Cơ sở dữ liệu và truy vấn
- **Mọi API danh sách phải phân trang**, giới hạn `size` tối đa 100. Danh sách lớn và tăng liên tục (audit, chấm công, sổ quỹ, thông báo) dùng **keyset/cursor**.
- Chỉ cho sắp xếp theo danh sách cột được phép (whitelist), cột đó phải có index phù hợp.
- Tắt `spring.jpa.open-in-view`. Quan hệ mặc định `LAZY`.
- Chống N+1: dùng `@EntityGraph`/fetch join có chủ đích hoặc `default_batch_fetch_size`; màn hình danh sách dùng **DTO projection**, không load entity đầy đủ.
- Báo cáo/tổng hợp: tính bằng SQL (group by, window function) qua `JdbcTemplate`/query native, không kéo dữ liệu lên Java để cộng.
- Mỗi truy vấn lọc/sắp xếp thường xuyên phải có index trong `docs/04`. Truy vấn mới phải kiểm tra `EXPLAIN (ANALYZE, BUFFERS)` trước khi merge.
- Tìm kiếm tên/số điện thoại dùng `pg_trgm`, không dùng `LIKE '%x%'` trên cột không có index trigram.
- Ghi nhiều bản ghi dùng batch insert. Giao dịch chỉ đọc đánh dấu `@Transactional(readOnly = true)`.
- Có test đếm số query (không vượt ngưỡng) cho các API danh sách chính.

## 5. Quy tắc dữ liệu
- **Tiền**: lưu `BIGINT` đơn vị đồng; tính bằng `BigDecimal`, làm tròn `HALF_UP` về đồng **một lần ở mức từng dòng lương**. Cấm dùng `double/float` cho tiền.
- **Thời gian**: lưu `timestamptz` (UTC); ngày công `work_date` tính theo múi giờ `Asia/Ho_Chi_Minh`. Giờ chấm công luôn lấy từ **server**.
- Dữ liệu tài chính (phiếu thu, lương, hoàn ứng, sổ quỹ) **không xóa cứng**; sửa/hủy phải có lý do và ghi `audit_logs`.
- Bảng đang bị khóa kỳ lương thì không cho sửa công, giờ làm thêm, hoàn ứng đã gắn vào kỳ đó.
- Dùng optimistic locking (`@Version`) cho phiếu sửa chữa, hoàn ứng, bản ghi công.

## 6. Bảo mật
- Spring Security + JWT (access ngắn hạn + refresh token xoay vòng). Mật khẩu băm bằng BCrypt hoặc Argon2.
- Kiểm tra quyền ở tầng service (không chỉ ở controller): nhân viên chỉ thấy dữ liệu của mình.
- Upload ảnh hóa đơn: kiểm tra loại file (magic bytes), giới hạn dung lượng, đổi tên ngẫu nhiên, không phục vụ trực tiếp từ thư mục public.
- Không log mật khẩu, token, dữ liệu cá nhân nhạy cảm. Cấu hình bí mật lấy từ biến môi trường.

## 7. Frontend (web)
- React + TypeScript (Vite), tổ chức theo **feature** (`features/ticket`, `features/payroll`…).
- Dữ liệu từ server dùng TanStack Query; bảng dùng phân trang/sắp xếp/lọc **phía server**. Form dùng React Hook Form + Zod.
- Gọi API qua một lớp `api/` duy nhất (axios instance gắn token, xử lý refresh, chuẩn hóa lỗi).
- Mọi màn hình có đủ trạng thái: đang tải, rỗng, lỗi, thành công. Không để trang trắng.

## 8. Test và hoàn thành
- Backend: JUnit 5 + Mockito cho logic; Testcontainers (PostgreSQL thật) cho repository và API; test riêng cho từng `PayStrategy` với ví dụ trong `docs/01`.
- Frontend: Vitest + Testing Library cho component/hook quan trọng.
- Một lát cắt chỉ **hoàn thành** khi: build xanh, test xanh, chạy thử trên trình duyệt đúng luồng, cập nhật tài liệu/OpenAPI, không còn TODO ẩn.

## 9. Ngôn ngữ
- Code, tên bảng/cột, tên API bằng **tiếng Anh**. Tài liệu, thông báo cho người dùng và giao diện bằng **tiếng Việt**.
