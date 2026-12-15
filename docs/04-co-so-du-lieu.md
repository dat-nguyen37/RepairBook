# 04 – Cơ sở dữ liệu và index

PostgreSQL + Flyway (`backend/src/main/resources/db/migration/V1__...sql`). Tên bảng/cột tiếng Anh, `snake_case`.

## 1. Quy ước chung
- Khóa chính `BIGINT GENERATED ALWAYS AS IDENTITY`. Phiếu, hoàn ứng, kỳ lương có thêm cột `code` (mã hiển thị, unique) như `PSC-2026-000123`.
- **Tiền: `BIGINT` đơn vị đồng**. Hệ số: `NUMERIC(4,2)`. Không dùng float.
- Thời điểm: `TIMESTAMPTZ`. Ngày nghiệp vụ (ngày công, ngày chi): `DATE`.
- Cột chung: `created_at`, `updated_at`, `created_by`, `updated_by`; bảng cần khóa lạc quan có `version BIGINT`.
- Trạng thái/loại: `VARCHAR` + `CHECK` (dễ đổi hơn enum của PostgreSQL), map sang `enum` Java.
- Dữ liệu nhân sự/khách chỉ **vô hiệu hóa** (`status`), dữ liệu tài chính **không xóa**.
- Extension: `pg_trgm`.

## 2. Sơ đồ quan hệ chính

```mermaid
erDiagram
    users ||--o| employees : "gắn với"
    employees ||--o{ pay_rates : "có lịch sử lương"
    employees ||--o{ attendance_records : "chấm công"
    attendance_records ||--o| overtime_entries : "sinh ra"
    customers ||--o{ tickets : "có"
    tickets ||--o{ ticket_items : "gồm"
    tickets ||--o{ ticket_payments : "thu tiền"
    tickets ||--o{ ticket_assignments : "gán thợ"
    employees ||--o{ ticket_assignments : "được gán"
    employees ||--o{ expense_claims : "gửi hoàn ứng"
    expense_claims ||--o{ expense_attachments : "ảnh hóa đơn"
    tickets ||--o{ expense_claims : "liên quan"
    payroll_periods ||--o{ payslips : "gồm"
    employees ||--o{ payslips : "nhận"
    payslips ||--o{ payslip_lines : "chi tiết"
    expense_claims }o--o| payroll_periods : "cộng vào kỳ"
    payroll_periods ||--o{ payroll_adjustments : "điều chỉnh"
```

## 3. Danh sách bảng

### Tài khoản và nhân viên
**`users`**: `id`, `username` (unique, lower), `password_hash`, `role` (OWNER/MANAGER/EMPLOYEE), `status` (ACTIVE/LOCKED), `employee_id` (unique, nullable), `failed_login_count`, `locked_until`, `last_login_at`.
- Index: unique `(lower(username))`; unique `(employee_id)` where not null.

**`refresh_tokens`**: `id`, `user_id`, `token_hash` (unique), `expires_at`, `revoked_at`, `replaced_by`.
- Index: unique `(token_hash)`; `(user_id)` where `revoked_at IS NULL`.

**`employees`**: `id`, `code` (unique), `full_name`, `phone`, `position`, `employment_type` (OFFICIAL/SEASONAL), `status` (ACTIVE/INACTIVE), `hired_on`, `left_on`, `note`.
- Index: unique `(code)`; `(status, full_name)`; GIN trigram `(full_name gin_trgm_ops)`, `(phone gin_trgm_ops)`.

**`pay_rates`**: `id`, `employee_id`, `pay_type` (MONTHLY/DAILY/HOURLY), `amount` BIGINT, `effective_from` DATE, `effective_to` DATE null, `created_by`.
- Index: `(employee_id, effective_from DESC)`. Ràng buộc không chồng khoảng hiệu lực (exclusion constraint `btree_gist` trên `employee_id` + `daterange`).

### Khách hàng và phiếu sửa chữa
**`customers`**: `id`, `name`, `phone`, `address`, `note`, `status`.
- Index: `(phone)`; GIN trigram `(name)`, `(phone)`; không unique số điện thoại (chỉ cảnh báo trùng).

**`tickets`**: `id`, `code` (unique), `customer_id`, `device_type`, `device_brand`, `device_model`, `problem_description`, `service_address`, `status` (NEW/ASSIGNED/IN_PROGRESS/COMPLETED/CLOSED/CANCELLED), `scheduled_at`, `completed_at`, `labor_total`, `parts_total`, `discount`, `total_amount`, `paid_amount`, `warranty_until` DATE, `version`, các cột chung.
- Index:
  - `(status, created_at DESC)` – danh sách theo trạng thái.
  - `(customer_id, created_at DESC)` – lịch sử khách.
  - `(created_at DESC)` – danh sách mới nhất.
  - `(completed_at)` where `status IN ('COMPLETED','CLOSED')` – tính hoa hồng/báo cáo theo kỳ.
  - `(warranty_until)` where `warranty_until IS NOT NULL` – nhắc hết hạn bảo hành.
  - `(total_amount - paid_amount)` partial where `status IN ('COMPLETED','CLOSED') AND total_amount > paid_amount` – công nợ khách (hoặc cột `debt_amount` có index partial).
- Check: `paid_amount >= 0`, `total_amount >= 0`.

**`ticket_assignments`**: `id`, `ticket_id`, `employee_id`, `role` (LEAD/HELPER), `commission_share` NUMERIC(5,2).
- Index: unique `(ticket_id, employee_id)`; `(employee_id, ticket_id)` – "phiếu của tôi".

**`ticket_items`**: `id`, `ticket_id`, `item_type` (LABOR/PART), `part_id` null, `name`, `quantity` NUMERIC(10,2), `unit_price`, `amount`.
- Index: `(ticket_id)`.

**`ticket_payments`**: `id`, `ticket_id`, `amount`, `method` (CASH/TRANSFER), `paid_at`, `received_by`, `note`, `cancelled_at` null.
- Index: `(ticket_id)`; `(paid_at DESC)`.

**`ticket_status_history`**: `id`, `ticket_id`, `from_status`, `to_status`, `changed_by`, `changed_at`, `note`.
- Index: `(ticket_id, changed_at)`.

### Chấm công và giờ làm thêm
**`attendance_records`**: `id`, `employee_id`, `work_date` DATE, `day_type` (WORK/LEAVE_PAID/LEAVE_UNPAID/ABSENT/HOLIDAY), `check_in_at`, `check_out_at`, `break_minutes` (default 0), `worked_minutes`, `regular_minutes`, `overtime_minutes`, `source` (SELF/MANAGER/REQUEST), `status` (CONFIRMED/PENDING/REJECTED), `request_reason`, `decided_by`, `decided_at`, `note`, `version`, các cột chung.
- Index/ràng buộc:
  - **unique `(employee_id, work_date)`**.
  - `(work_date, employee_id)` – bảng công theo ngày/tháng.
  - `(status, work_date)` where `status = 'PENDING'` – hàng đợi duyệt.
- Check: `check_out_at IS NULL OR check_out_at > check_in_at`; `break_minutes >= 0`.
- Các cột `*_minutes` được tính và lưu khi ghi (để báo cáo cộng nhanh), tính lại khi sửa.

**`overtime_entries`**: `id`, `attendance_id` (unique), `employee_id`, `work_date`, `minutes`, `decision` (PENDING/PAID/UNPAID), `multiplier` NUMERIC(4,2) null, `decided_by`, `decided_at`, `note`.
- Index: `(decision, work_date)` where `decision = 'PENDING'`; `(employee_id, work_date)`.
- Check: `decision <> 'PAID' OR multiplier IS NOT NULL`.

### Hoàn ứng chi tiêu
**`expense_claims`**: `id`, `code` (unique), `employee_id`, `ticket_id` null, `description`, `amount` > 0, `spent_on` DATE, `status` (SUBMITTED/APPROVED/REJECTED/CANCELLED), `source` (SELF/MANAGER), `submitted_by`, `decided_by`, `decided_at`, `reject_reason`, `payroll_period_id` null, `version`, các cột chung.
- Index:
  - `(status, created_at DESC)` – danh sách; partial `(created_at)` where `status = 'SUBMITTED'` – hàng đợi chờ duyệt.
  - `(employee_id, created_at DESC)` – của tôi.
  - `(payroll_period_id)` where not null – gom vào bảng lương.
  - `(ticket_id)` where not null.
- Check: `status <> 'REJECTED' OR reject_reason IS NOT NULL`; `status <> 'APPROVED' OR decided_by IS NOT NULL`.

**`expense_attachments`**: `id`, `claim_id`, `storage_key`, `original_name`, `content_type`, `size_bytes`, `thumbnail_key`, `created_at`.
- Index: `(claim_id)`.

### Lương
**`payroll_periods`**: `id`, `year`, `month`, `status` (OPEN/LOCKED/PAID), `standard_workdays` (công chuẩn của kỳ, NUMERIC(4,1), tự đặt: 26, 27…), `standard_hours`, `locked_at`, `locked_by`, `paid_at`, `paid_by`.
- Index: **unique `(year, month)`**.

**`payroll_period_employees`**: `period_id`, `employee_id`, `standard_workdays_override` NUMERIC(4,1) null – ghi đè công chuẩn riêng cho một nhân viên trong kỳ (nếu cần).
- Khóa chính `(period_id, employee_id)`.

**`payroll_adjustments`**: `id`, `period_id`, `employee_id`, `type` (BONUS/PENALTY/ADVANCE), `amount` > 0, `reason`, `created_by`.
- Index: `(period_id, employee_id)`.

**`payslips`**: `id`, `period_id`, `employee_id`, `pay_type`, `rate_amount`, `standard_workdays` (công chuẩn đã dùng, lưu cứng khi chốt), `regular_minutes`, `paid_overtime_minutes`, `gross_amount`, `deduction_amount`, `net_amount`, `status`.
- Index: **unique `(period_id, employee_id)`**; `(employee_id, period_id DESC)`.

**`payslip_lines`**: `id`, `payslip_id`, `line_type` (BASE/EXTRA_DAYS/OVERTIME/COMMISSION/BONUS/PENALTY/ADVANCE/REIMBURSEMENT), `description`, `quantity`, `unit_amount`, `amount` (có dấu), `ref_type`, `ref_id`.
- Index: `(payslip_id)`; `(ref_type, ref_id)`.

Phiếu lương chỉ được **ghi bản chính thức khi chốt** (snapshot); khi kỳ `OPEN` chỉ tính tạm trong bộ nhớ/bảng nháp.

### Vật tư, mua hàng, kho (giai đoạn sau)
**`suppliers`**: `id`, `name`, `phone`, `address`, `note`. Index trigram `(name)`.
**`parts`**: `id`, `sku` (unique), `name`, `unit`, `cost_price`, `sale_price`, `stock_qty`, `min_stock`, `status`. Index: unique `(sku)`; trigram `(name)`; partial `(id)` where `stock_qty <= min_stock`.
**`purchase_orders`**: `id`, `code`, `supplier_id`, `purchased_on`, `total_amount`, `paid_amount`, `status`, `note`. Index `(purchased_on DESC)`, `(supplier_id, purchased_on DESC)`.
**`purchase_order_items`**: `id`, `purchase_order_id`, `part_id`, `quantity`, `unit_cost`, `amount`. Index `(purchase_order_id)`.
**`stock_movements`**: `id`, `part_id`, `movement_type` (IN/OUT/ADJUST), `quantity` (có dấu), `ref_type`, `ref_id`, `created_at`, `created_by`. Index: `(part_id, created_at DESC)`, `(ref_type, ref_id)`.

### Sổ quỹ
**`cash_transactions`**: `id`, `direction` (IN/OUT), `account` (CASH/BANK), `amount` > 0, `category`, `ref_type`, `ref_id`, `occurred_at`, `note`, `reversed_of` null, `created_by`.
- Index: `(occurred_at DESC, id DESC)` – keyset phân trang; `(account, occurred_at)`; `(category, occurred_at)`; `(ref_type, ref_id)`.
- Hủy giao dịch = tạo giao dịch đảo (`reversed_of` trỏ về giao dịch gốc), không xóa.

### Hệ thống
**`notifications`**: `id`, `user_id`, `type`, `title`, `body`, `ref_type`, `ref_id`, `created_at`, `read_at`.
- Index: `(user_id, created_at DESC, id DESC)`; partial `(user_id)` where `read_at IS NULL` – đếm chưa đọc.

**`audit_logs`**: `id`, `actor_id`, `action`, `entity_type`, `entity_id`, `before_json` JSONB, `after_json` JSONB, `reason`, `created_at`.
- Index: `(entity_type, entity_id, created_at DESC)`; `(actor_id, created_at DESC)`; `(created_at DESC, id DESC)`.
- Bảng tăng nhanh: cân nhắc **partition theo tháng** khi dữ liệu lớn.

**`outbox_events`**: `id`, `event_id` (unique), `aggregate_type`, `aggregate_id`, `event_type`, `payload` JSONB, `created_at`, `published_at`.
- Index: partial `(id)` where `published_at IS NULL`.

**`processed_events`**: `event_id` (PK), `consumer`, `processed_at` – để consumer idempotent.

**`notes`**: `id`, `owner_type`, `owner_id`, `content`, `created_by`, `created_at`. Index `(owner_type, owner_id, created_at DESC)`.

**`shop_settings`**: `key` (PK), `value`, `updated_at`, `updated_by`.

## 4. Ràng buộc nghiệp vụ nên đặt ở database
- `attendance_records`: unique `(employee_id, work_date)`; check giờ ra > giờ vào.
- `payroll_periods`: unique `(year, month)`; `payslips`: unique `(period_id, employee_id)`.
- `overtime_entries`: unique `attendance_id`; check hệ số bắt buộc khi `PAID`.
- `expense_claims`: check `amount > 0`; check có lý do khi `REJECTED`.
- `pay_rates`: không chồng khoảng hiệu lực.
- Khóa ngoại đầy đủ; `ON DELETE RESTRICT` cho dữ liệu tài chính.

## 5. Dữ liệu mẫu để kiểm chứng hiệu năng
Script `deploy/seed/` sinh: 50.000 khách, 200.000 phiếu (kèm dòng chi tiết và thu tiền), 20 nhân viên × 3 năm chấm công (~ 20.000 bản ghi) và mở rộng lên 300.000 để thử, 20.000 hoàn ứng, 500.000 giao dịch sổ quỹ. Với mỗi truy vấn chính, lưu kết quả `EXPLAIN (ANALYZE, BUFFERS)` vào `docs/perf/` để chứng minh index hoạt động.
