# 05 – Quy ước và danh sách API

Base URL: `/api/v1`. Tài liệu chi tiết sinh tự động bằng springdoc (`/swagger-ui`); file này là hợp đồng thiết kế ban đầu.

## 1. Quy ước
- JSON, `camelCase`. Tiền là **số nguyên đồng** (`"amount": 250000`). Thời điểm theo ISO-8601 có múi giờ; ngày nghiệp vụ dạng `yyyy-MM-dd`.
- Xác thực: header `Authorization: Bearer <accessToken>`.
- Danh sách: `?page=0&size=20&sort=createdAt,desc&q=...` + bộ lọc riêng; trả `PageResponse` (offset) hoặc `CursorResponse` (keyset), xem `docs/03`.
- Lỗi: `application/problem+json` (RFC 7807) kèm `code` và `errors[]`.
- Thay đổi dữ liệu có khóa lạc quan: client gửi `version`; sai version trả `409`.
- Thao tác nhạy cảm (duyệt, chốt, hủy) nhận `reason` khi cần, và là **idempotent**.

| HTTP | Ý nghĩa |
|---|---|
| 400 | Dữ liệu sai (kèm `errors[]`) |
| 401 | Chưa đăng nhập / token hết hạn |
| 403 | Không đủ quyền / không phải dữ liệu của mình |
| 404 | Không tìm thấy |
| 409 | Xung đột version hoặc trạng thái không cho phép |
| 422 | Vi phạm quy tắc nghiệp vụ (ví dụ kỳ lương đã chốt) |

Ký hiệu quyền: **O** chủ, **M** quản lý, **E** nhân viên (chỉ dữ liệu của mình).

## 2. Xác thực
| Method | Path | Quyền | Mô tả |
|---|---|---|---|
| POST | `/auth/login` | công khai | Đăng nhập → `accessToken`, `refreshToken` |
| POST | `/auth/refresh` | công khai | Đổi refresh token lấy cặp token mới |
| POST | `/auth/logout` | đã đăng nhập | Thu hồi refresh token |
| GET | `/auth/me` | đã đăng nhập | Thông tin tài khoản và vai trò |
| POST | `/auth/change-password` | đã đăng nhập | Đổi mật khẩu |
| POST | `/users/{id}/reset-password` | O, M | Đặt lại mật khẩu cho nhân viên |
| POST | `/users` · PATCH `/users/{id}` | O | Tạo tài khoản / khóa-mở khóa |

## 3. Nhân viên và mức lương
| Method | Path | Quyền | Mô tả |
|---|---|---|---|
| GET | `/employees` | O, M | Danh sách (lọc `status`, `employmentType`, `q`) |
| POST | `/employees` | O | Tạo nhân viên |
| GET | `/employees/{id}` | O, M, E(mình) | Chi tiết |
| PATCH | `/employees/{id}` | O | Sửa hồ sơ, nghỉ việc |
| GET | `/employees/{id}/pay-rates` | O | Lịch sử mức lương |
| POST | `/employees/{id}/pay-rates` | O | Thêm mức lương mới (tự đóng mức cũ) |

## 4. Khách hàng
| Method | Path | Quyền | Mô tả |
|---|---|---|---|
| GET | `/customers` | O, M | Danh sách, tìm `q` theo tên/số điện thoại |
| POST | `/customers` | O, M | Tạo (trả cảnh báo nếu trùng số điện thoại) |
| GET | `/customers/{id}` | O, M | Chi tiết + công nợ |
| PATCH | `/customers/{id}` | O, M | Sửa |
| GET | `/customers/{id}/tickets` | O, M | Lịch sử phiếu (phân trang) |
| POST | `/customers/import` | O, M | Nhập Excel (có `?dryRun=true` để xem trước) |

## 5. Phiếu sửa chữa
| Method | Path | Quyền | Mô tả |
|---|---|---|---|
| GET | `/tickets` | O, M; E (chỉ phiếu được gán) | Lọc `status`, `technicianId`, `customerId`, `from`, `to`, `q`, `hasDebt` |
| POST | `/tickets` | O, M | Tạo phiếu |
| GET | `/tickets/{id}` | O, M, E(được gán) | Chi tiết (dòng, thu tiền, lịch sử) |
| PATCH | `/tickets/{id}` | O, M | Sửa thông tin (kèm `version`) |
| POST | `/tickets/{id}/assignments` | O, M | Gán/đổi thợ |
| POST | `/tickets/{id}/transitions` | O, M, E(được gán) | Chuyển trạng thái `{ "to": "IN_PROGRESS", "note": "" }` |
| PUT | `/tickets/{id}/items` | O, M; E(được gán, chỉ dòng vật tư) | Cập nhật dòng công/vật tư |
| POST | `/tickets/{id}/payments` | O, M | Thu tiền |
| POST | `/tickets/{id}/payments/{pid}/cancel` | O, M | Hủy khoản thu (có lý do) |
| GET | `/tickets/{id}/receipt.pdf` | O, M | Biên nhận PDF |
| GET | `/tickets/export` | O, M | Xuất Excel theo bộ lọc hiện tại |

## 6. Chấm công
| Method | Path | Quyền | Mô tả |
|---|---|---|---|
| POST | `/attendance/check-in` | E | Vào ca (giờ lấy từ server) |
| POST | `/attendance/check-out` | E | Ra ca |
| GET | `/attendance/me` | E | Công của tôi theo tháng `?month=2026-12` |
| POST | `/attendance/requests` | E | Yêu cầu bổ sung công |
| GET | `/attendance` | O, M | Bảng công theo `from`, `to`, `employeeId`, `status` |
| PUT | `/attendance/{employeeId}/{workDate}` | O, M | Ghi/sửa công (bắt buộc `reason` khi sửa) |
| POST | `/attendance/bulk` | O, M | Ghi công cả nhóm cho một ngày |
| POST | `/attendance/{id}/approve` · `/reject` | O, M | Duyệt/từ chối yêu cầu bổ sung |
| GET | `/overtime` | O, M | Giờ làm thêm theo `decision`, `from`, `to` |
| POST | `/overtime/{id}/decision` | O, M | `{ "decision": "PAID", "multiplier": 1.5 }` hoặc `UNPAID` |
| GET | `/attendance/export` | O, M | Xuất bảng công tháng ra Excel |

## 7. Hoàn ứng chi tiêu
| Method | Path | Quyền | Mô tả |
|---|---|---|---|
| POST | `/expense-claims` | E, O, M | Tạo đề nghị, `multipart/form-data` (các trường + `files[]` ảnh hóa đơn). O/M có thể thêm `employeeId` để tạo hộ và `autoApprove=true` |
| GET | `/expense-claims` | O, M; E (của mình) | Lọc `status`, `employeeId`, `from`, `to` |
| GET | `/expense-claims/{id}` | O, M, E(của mình) | Chi tiết + ảnh |
| POST | `/expense-claims/{id}/attachments` | E(của mình, khi SUBMITTED), O, M | Thêm ảnh |
| GET | `/expense-claims/{id}/attachments/{aid}` | O, M, E(của mình) | Tải ảnh (có kiểm quyền) |
| POST | `/expense-claims/{id}/approve` | O, M | Duyệt → cộng vào lương kỳ đang mở |
| POST | `/expense-claims/{id}/reject` | O, M | Từ chối, bắt buộc `reason` |
| POST | `/expense-claims/{id}/cancel` | E(của mình, khi SUBMITTED) | Hủy đề nghị |

Ví dụ tạo hộ và duyệt ngay (quản lý): `POST /expense-claims` với `employeeId=12`, `amount=180000`, `description=Mua ống đồng`, `spentOn=2026-12-14`, `autoApprove=true`, `files[]=...` → trả `201` với `status=APPROVED`, `source=MANAGER`.

## 8. Bảng lương
| Method | Path | Quyền | Mô tả |
|---|---|---|---|
| GET | `/payroll/periods` | O, M | Danh sách kỳ |
| POST | `/payroll/periods` | O | Mở kỳ lương: `year`, `month`, `standardWorkdays` (ví dụ 26 hoặc 27; mặc định lấy từ cấu hình) |
| PUT | `/payroll/periods/{id}/standard-workdays` | O, M | Sửa công chuẩn của kỳ khi còn OPEN |
| PUT | `/payroll/periods/{id}/employees/{employeeId}/standard-workdays` | O, M | Ghi đè công chuẩn riêng cho một nhân viên (khi kỳ còn OPEN) |
| GET | `/payroll/periods/{id}/preview` | O, M | Xem tính tạm toàn bộ nhân viên |
| GET | `/payroll/periods/{id}/payslips/{employeeId}` | O, M, E(mình, sau khi chốt) | Phiếu lương chi tiết |
| POST | `/payroll/periods/{id}/adjustments` | O, M | Thêm thưởng/phạt/ứng |
| DELETE | `/payroll/adjustments/{id}` | O, M | Xóa điều chỉnh (khi kỳ còn OPEN) |
| POST | `/payroll/periods/{id}/lock` | O | Chốt lương (idempotent, báo lỗi nếu còn giờ làm thêm chờ quyết định) |
| POST | `/payroll/periods/{id}/unlock` | O | Mở khóa (bắt buộc `reason`) |
| POST | `/payroll/periods/{id}/pay` | O | Đánh dấu đã trả → sinh giao dịch chi |
| GET | `/payroll/periods/{id}/export` | O, M | Xuất bảng lương Excel |
| GET | `/payroll/me/payslips` | E | Danh sách phiếu lương của tôi |

## 9. Sổ quỹ, báo cáo
| Method | Path | Quyền | Mô tả |
|---|---|---|---|
| GET | `/cashbook/transactions` | O, M | **Cursor**: lọc `account`, `category`, `from`, `to` |
| POST | `/cashbook/transactions` | O, M | Thu/chi thủ công |
| POST | `/cashbook/transactions/{id}/reverse` | O | Hủy bằng giao dịch đảo (có lý do) |
| GET | `/cashbook/balance` | O, M | Số dư theo quỹ/ngày |
| GET | `/reports/dashboard` | O, M | Tổng quan (có cache ngắn khi bật) |
| GET | `/reports/profit-loss` | O | Lãi lỗ theo `groupBy=month\|service\|technician` |
| GET | `/reports/debts` | O, M | Công nợ khách / nhà cung cấp |
| GET | `/reports/*/export` | O, M | Xuất Excel từng báo cáo |

## 10. Vật tư, mua hàng (giai đoạn sau)
`/parts`, `/suppliers`, `/purchase-orders` (CRUD + `POST /purchase-orders/{id}/receive` nhập kho), `/stock-movements` (cursor), `/parts/import` (Excel).

## 11. Thông báo, nhật ký, cấu hình, tệp
| Method | Path | Quyền | Mô tả |
|---|---|---|---|
| GET | `/notifications` | đã đăng nhập | **Cursor**, của chính mình |
| GET | `/notifications/unread-count` | đã đăng nhập | Số chưa đọc |
| POST | `/notifications/{id}/read` · `/read-all` | đã đăng nhập | Đánh dấu đã đọc |
| GET | `/audit-logs` | O | **Cursor**: lọc `entityType`, `entityId`, `actorId`, `from`, `to` |
| GET · PUT | `/settings` | O | Cấu hình cửa hàng |
| GET | `/files/{key}` | có quyền với tài nguyên chứa tệp | Tải tệp (hoặc URL ký thời hạn) |

## 12. WebSocket (STOMP)
- Endpoint: `/ws` (SockJS tùy chọn). Gửi `Authorization` trong header `CONNECT`.
- Đăng ký: `/user/queue/notifications` (thông báo cá nhân).
- Payload: `{ "id": 991, "type": "EXPENSE_SUBMITTED", "title": "...", "refType": "EXPENSE_CLAIM", "refId": 57, "createdAt": "..." }`.
- Realtime chỉ là đường đẩy nhanh; nguồn sự thật là `GET /notifications`.
