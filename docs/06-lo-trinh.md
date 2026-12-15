# 06 – Lộ trình theo lát cắt dọc

Mỗi lát cắt = **database → backend → web** của một chức năng, kết thúc bằng một thứ **chạy lên và dùng được**. Không làm hết backend rồi mới làm giao diện.

## Định nghĩa "xong" cho mọi lát cắt
- [ ] Migration Flyway mới, entity/repository/service/controller đúng kiến trúc `docs/03`.
- [ ] API có phân trang/lọc/sắp xếp theo quy ước, index đúng `docs/04`.
- [ ] Test: logic (unit), repository + API (Testcontainers), ArchUnit; web có test cho phần quan trọng.
- [ ] Màn hình web chạy được luồng chính, có trạng thái tải/rỗng/lỗi.
- [ ] Chạy `docker compose up` là xem được; README/OpenAPI cập nhật.
- [ ] Với danh sách lớn: đã kiểm tra `EXPLAIN ANALYZE` trên dữ liệu seed.

## Lát cắt 0 – Khung dự án
- Monorepo (`backend/`, `web/`, `deploy/`), Docker Compose (PostgreSQL), GitHub Actions CI.
- Backend: Spring Boot, cấu hình Flyway, `common` (lỗi chuẩn RFC 7807, `PageResponse`, `Money`), ArchUnit khung, Actuator.
- Web: Vite + React + TS, router, theme MUI, layout (menu, thanh trên), axios instance, trang 404.
- **Xem được**: `docker compose up` → web hiện khung ứng dụng, `/actuator/health` OK.

## Lát cắt 1 – Đăng nhập, nhân viên, mức lương
- Backend: `users`, `refresh_tokens`, `employees`, `pay_rates`; đăng nhập JWT + refresh xoay vòng; phân quyền O/M/E; tài khoản chủ khởi tạo bằng seed; `audit_logs` nền tảng.
- Web: trang đăng nhập, bảo vệ route theo vai trò, danh sách nhân viên (bảng phân trang server), form tạo/sửa, quản lý lịch sử mức lương, tài khoản.
- Test: đăng nhập sai/khóa tạm, refresh token dùng lại bị thu hồi, nhân viên không xem được người khác.
- **Xem được**: đăng nhập, thêm nhân viên, đặt kiểu lương (tháng/ngày/giờ) và mức lương.

## Lát cắt 2 – Khách hàng và phiếu sửa chữa
- Backend: `customers`, `tickets`, `ticket_assignments`, `ticket_items`, `ticket_payments`, `ticket_status_history`; State pattern cho trạng thái; tìm kiếm trigram; thu tiền nhiều lần, tính còn nợ; PDF biên nhận.
- Web: danh sách khách, danh sách phiếu (lọc theo trạng thái/thợ/ngày/nợ), tạo phiếu, trang chi tiết phiếu (dòng công/vật tư, thu tiền, lịch sử), thợ thấy "phiếu của tôi".
- Test: chuyển trạng thái sai bị chặn, tổng tiền đúng, thu quá số tiền bị chặn, số query ở danh sách không vượt ngưỡng.
- **Xem được**: tạo phiếu → gán thợ → hoàn thành → thu tiền → in biên nhận.

## Lát cắt 3 – Chấm công và giờ làm thêm
- Backend: `attendance_records`, `overtime_entries`; tính `worked/regular/overtime_minutes`; tự chấm công (giờ server), quản lý ghi hộ/hàng loạt, yêu cầu bổ sung công + duyệt; quyết định giờ làm thêm (PAID + hệ số / UNPAID); nhật ký khi sửa.
- Web: nút Vào ca/Ra ca; lịch công tháng của tôi; bảng công tháng cho quản lý (ô theo ngày × nhân viên); hàng đợi duyệt; màn hình quyết định giờ làm thêm.
- Test: làm 6 giờ → 0,75 công; làm 10 giờ → 8 giờ công + 2 giờ làm thêm `PENDING`; trùng ngày bị chặn; nhân viên sửa công người khác bị 403.
- **Xem được**: thợ chấm công, quản lý ghi hộ, duyệt bổ sung, quyết định làm thêm.

## Lát cắt 4 – Hoàn ứng chi tiêu có ảnh hóa đơn
- Backend: `expense_claims`, `expense_attachments`, `FileStorage` (local) với kiểm tra loại file/dung lượng/thumbnail; luồng gửi → duyệt/từ chối/hủy; **quản lý tạo hộ + duyệt ngay**; idempotent + optimistic lock; gắn kỳ lương đang mở khi duyệt (tạo kỳ nếu chưa có theo cấu hình).
- Web: form gửi hoàn ứng (chụp/chọn nhiều ảnh, xem trước), danh sách của tôi, hàng đợi duyệt cho quản lý (xem ảnh phóng to, duyệt/từ chối kèm lý do), form "tạo hộ + duyệt".
- Test: duyệt hai lần không cộng hai lần; từ chối bắt buộc lý do; kỳ đã chốt thì không duyệt được; file giả mạo đuôi ảnh bị từ chối.
- **Xem được**: nhân viên gửi hóa đơn → quản lý duyệt; quản lý tự nhập hộ nhân viên không dùng phần mềm.

## Lát cắt 5 – Bảng lương
- Backend: `payroll_periods`, `payroll_period_employees`, `payroll_adjustments`, `payslips`, `payslip_lines`; công chuẩn đặt theo kỳ (có ghi đè từng người); dòng `EXTRA_DAYS` cho lương tháng làm vượt công; `PayStrategy` (Monthly/Daily/Hourly) + registry; `PayrollCalculator`; hoa hồng (tùy chọn bật); xem tính tạm; **chốt lương** (snapshot, khóa công/làm thêm/hoàn ứng, advisory lock); mở khóa có lý do; xuất Excel bảng lương và phiếu lương PDF.
- Web: danh sách kỳ, màn hình bảng lương (từng nhân viên, mở rộng xem từng dòng), thêm thưởng/phạt/ứng, nút Chốt/Mở khóa/Đã trả, nhân viên xem phiếu lương của mình.
- Test: **toàn bộ ví dụ ở `docs/01` mục 3.8 thành test case** (gồm công chuẩn 26/27 và công vượt); test hợp đồng chung cho các strategy; chốt hai lần không tạo trùng; còn làm thêm `PENDING` thì không chốt được.
- **Xem được**: ra bảng lương tháng đúng số, chốt, xuất Excel.

## Lát cắt 6 – Thông báo realtime
- Backend: `notifications`, `NotificationSender`, STOMP WebSocket có xác thực JWT, domain event (`TicketAssigned`, `ExpenseSubmitted/Decided`, `AttendanceRequested`…) → thông báo (AFTER_COMMIT, `@Async`).
- Web: chuông thông báo, số chưa đọc, danh sách cursor, bấm vào đi tới đúng màn hình; tự cập nhật danh sách liên quan.
- Test: mất kết nối vẫn đọc được thông báo qua REST; nhân viên không nhận thông báo của người khác.
- **Xem được**: nhân viên gửi hoàn ứng, quản lý thấy thông báo hiện ngay không cần tải lại.

## Lát cắt 7 – Sổ quỹ, báo cáo, Excel
- Backend: `cash_transactions` (tự sinh từ thu phiếu, trả lương; nhập tay các khoản khác), hủy bằng giao dịch đảo; dashboard và báo cáo bằng SQL tổng hợp; xuất Excel streaming (`AbstractExcelExporter`); nhập Excel khách hàng với dry-run.
- Web: sổ quỹ (cursor), số dư, dashboard biểu đồ, báo cáo lãi lỗ/công nợ, nút xuất Excel, màn hình nhập Excel có xem trước lỗi.
- Test: lãi lỗ khớp tổng thu/chi mẫu; xuất 100.000 dòng không tăng bộ nhớ đột biến.
- **Xem được**: dashboard, sổ quỹ, tải file Excel, nhập danh sách khách.

## Lát cắt 8 – Vật tư, mua hàng, kho
- Backend: `parts`, `suppliers`, `purchase_orders`, `stock_movements`; xuất kho tự động khi phiếu sửa chữa dùng vật tư; cảnh báo tồn thấp; công nợ nhà cung cấp.
- Web: danh mục vật tư, phiếu mua kèm ảnh hóa đơn, tồn kho, nhập Excel danh mục.

## Lát cắt 9 – Redis và Kafka (tùy chọn có điều kiện)
- Redis (profile `redis`): `TokenStore`, `RateLimiter`, `CacheStore` có bản in-memory và Redis; cache dashboard và danh mục; đo trước/sau.
- Kafka (profile `kafka`): `OutboxKafkaEventPublisher`, job đẩy outbox, consumer idempotent (`processed_events`) cho thông báo/nhật ký/xuất Excel nền.
- Test tích hợp bật/tắt từng profile; hệ thống vẫn chạy khi tắt.
- Ghi vào README đúng mức đã triển khai.

## Lát cắt 10 – App Flutter cho thợ
- Đăng nhập, chấm công, phiếu được gán (cập nhật trạng thái, ghi vật tư), gửi hoàn ứng chụp ảnh hóa đơn, xem phiếu lương, nhận push (FCM), lưu nháp offline.

## Lát cắt 11 – Hoàn thiện để đưa lên CV
- README đẹp (giới thiệu, ảnh/GIF demo, sơ đồ kiến trúc, cách chạy bằng một lệnh), tài khoản demo, dữ liệu mẫu, OpenAPI, kết quả `EXPLAIN ANALYZE` trước/sau tối ưu, hướng dẫn triển khai Docker + Nginx.

## Prompt mẫu cho Antigravity

**Bắt đầu một lát cắt**
```
Đọc AGENTS.md và docs/01-chuc-nang.md, docs/03-kien-truc.md, docs/04-co-so-du-lieu.md,
docs/05-api.md. Thực hiện "Lát cắt N – <tên>" trong docs/06-lo-trinh.md.
Làm cả backend và web, tuân thủ đúng kiến trúc và quy tắc truy vấn trong AGENTS.md.
Trước khi code, liệt kê kế hoạch các file sẽ tạo/sửa để mình xem. Sau khi xong, chạy test,
chạy ứng dụng, và tóm tắt những gì đã làm, những gì chưa làm.
```

**Khi nghiệp vụ mơ hồ**
```
Nghiệp vụ ở phần <...> chưa rõ. Đừng tự đoán: nêu các phương án, ghi vào mục "Câu hỏi mở"
của docs/01-chuc-nang.md rồi dừng để mình quyết.
```

**Rà soát chất lượng sau mỗi lát cắt**
```
Rà soát lát cắt vừa làm theo checklist: SOLID, controller không chứa nghiệp vụ, không trả entity ra API,
phân trang có giới hạn, có N+1 không, index đã đủ chưa (cho EXPLAIN ANALYZE), tiền dùng BigDecimal/BIGINT,
phân quyền ở service, test đã phủ các quy tắc trong docs/01. Liệt kê vấn đề và sửa.
```
