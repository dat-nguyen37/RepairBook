# 01 – Mô tả chức năng

## 1. Phạm vi

Phục vụ một cửa hàng sửa điện lạnh nhỏ (chủ, quản lý, vài thợ). Có thể mở rộng nhiều cửa hàng sau này nhưng **bản đầu chỉ một cửa hàng**, không làm multi-tenant.

Thiết bị chính: web quản lý (chủ/quản lý), web hoặc app Flutter cho thợ (chấm công, xem phiếu, gửi hoàn ứng).

## 2. Vai trò và quyền

| Chức năng | OWNER (chủ) | MANAGER (quản lý) | EMPLOYEE (nhân viên/thợ) |
|---|---|---|---|
| Quản lý tài khoản, nhân viên, mức lương | ✔ | Xem, không sửa lương | ✘ |
| Khách hàng | ✔ | ✔ | Xem khách của phiếu mình |
| Phiếu sửa chữa | ✔ | ✔ (tạo, gán thợ, sửa, thu tiền) | Xem phiếu được gán, cập nhật trạng thái, ghi vật tư đã dùng |
| Chấm công | ✔ | Ghi/sửa/duyệt cho mọi người | Tự chấm công, gửi yêu cầu bổ sung công |
| Quyết định giờ làm thêm | ✔ | ✔ | Chỉ xem của mình |
| Hoàn ứng chi tiêu | ✔ | Tạo thay, duyệt/từ chối | Tạo của mình, xem của mình |
| Bảng lương, chốt lương | ✔ | Xem, tạo điều chỉnh (thưởng/phạt/ứng) | Xem phiếu lương của mình sau khi chốt |
| Sổ quỹ, báo cáo lãi lỗ | ✔ | Xem (theo cấu hình chủ) | ✘ |
| Mua vật tư, kho | ✔ | ✔ | Xem tồn kho |
| Cấu hình cửa hàng | ✔ | ✘ | ✘ |

Nguyên tắc: nhân viên **chỉ thấy dữ liệu của chính mình**; kiểm tra quyền ở tầng service.

## 3. Các module

### 3.1 Tài khoản và xác thực
- Đăng nhập bằng tên đăng nhập + mật khẩu, đăng xuất, đổi mật khẩu, quên/đặt lại mật khẩu (quản lý đặt lại cho nhân viên).
- Chủ/quản lý tạo tài khoản cho nhân viên; có thể khóa tài khoản. Nhân viên **có thể không có tài khoản** (quản lý nhập hộ mọi thứ).
- JWT access ngắn hạn + refresh token xoay vòng; đăng xuất thu hồi refresh token.

### 3.2 Nhân viên và mức lương
- Hồ sơ: mã, họ tên, số điện thoại, chức danh, loại hợp đồng (`OFFICIAL` chính thức / `SEASONAL` thời vụ), ngày vào làm, trạng thái (đang làm/nghỉ việc), ghi chú.
- **Kiểu trả lương** (mỗi nhân viên cấu hình riêng):
  - `MONTHLY` theo tháng: dành cho nhân viên chính thức.
  - `DAILY` theo ngày (**kiểu chính của thời vụ**, lương thỏa thuận theo ngày), `HOURLY` theo giờ (dự phòng cho người làm theo giờ).
- Mức lương có **lịch sử hiệu lực** (`effective_from`, `effective_to`): đổi lương không làm sai các bảng lương cũ.
- Nghỉ việc thì đổi trạng thái, không xóa.

### 3.3 Khách hàng
- Tên, số điện thoại, địa chỉ, ghi chú. Tìm nhanh theo tên/số điện thoại (không phân biệt dấu càng tốt).
- Xem lịch sử phiếu, tổng tiền đã thu, công nợ của từng khách.
- Cảnh báo trùng số điện thoại khi tạo mới.

### 3.4 Phiếu sửa chữa
- Thông tin: khách, địa chỉ làm việc, loại thiết bị (điều hòa, tủ lạnh, máy giặt, khác), hãng/model, mô tả lỗi, hẹn ngày giờ, ghi chú.
- **Trạng thái** (State): `NEW` → `ASSIGNED` → `IN_PROGRESS` → `COMPLETED` → `CLOSED`; có thể `CANCELLED` từ `NEW/ASSIGNED/IN_PROGRESS`. Mỗi lần chuyển trạng thái ghi lịch sử (ai, lúc nào). Chỉ cho chuyển theo luồng hợp lệ.
- **Gán thợ**: một thợ chính, có thể thêm thợ phụ; mỗi người có tỷ lệ chia hoa hồng (nếu bật hoa hồng).
- **Dòng chi tiết**: tiền công (nhân công) và vật tư dùng (chọn từ danh mục hoặc nhập tay, số lượng, đơn giá). Tổng tiền = Σ dòng − giảm giá.
- **Thu tiền**: nhiều lần thu cho một phiếu (tiền mặt/chuyển khoản), tính còn nợ. Phiếu `COMPLETED` mà còn nợ thì hiện trong công nợ khách.
- **Bảo hành**: ngày hết hạn bảo hành; nhắc bảo trì định kỳ (ví dụ vệ sinh điều hòa sau 6 tháng).
- Xuất phiếu/biên nhận PDF để gửi khách.
- Phiếu đã `CLOSED` không sửa được dòng tiền; muốn sửa phải mở lại (chỉ quản lý/chủ) và để lại lý do.

### 3.5 Chấm công
Mỗi nhân viên có **tối đa một bản ghi công mỗi ngày** (`work_date`), gồm giờ vào, giờ ra, phút nghỉ (mặc định 0) và loại ngày.

Có hai cách ghi, dùng song song:
1. **Nhân viên tự chấm**: bấm "Vào ca"/"Ra ca"; giờ lấy từ server. Có thể bật tùy chọn kèm ảnh/vị trí (cấu hình cửa hàng).
2. **Quản lý ghi hộ**: ghi cho từng người hoặc cả nhóm trong một ngày, sửa giờ, đánh dấu nghỉ.

Yêu cầu bổ sung công: nhân viên quên chấm thì gửi (ngày, giờ vào/ra, lý do), trạng thái `PENDING` đến khi quản lý duyệt hoặc từ chối.

Loại ngày: `WORK` (đi làm), `LEAVE_PAID` (nghỉ phép có lương), `LEAVE_UNPAID` (nghỉ không lương), `ABSENT` (vắng), `HOLIDAY` (nghỉ lễ).

Quy tắc:
- Mỗi bản ghi có nguồn (`SELF`/`MANAGER`/`REQUEST`) và trạng thái (`CONFIRMED`/`PENDING`/`REJECTED`). Chỉ bản ghi `CONFIRMED` được tính lương.
- Quản lý sửa công của người khác **bắt buộc nhập lý do**; lưu giá trị cũ/mới vào nhật ký.
- Công của tháng đã chốt lương thì bị khóa.

### 3.6 Tính công và giờ làm thêm
- **Ca chuẩn = 8 giờ (480 phút)**, cấu hình được.
- `worked_minutes = (giờ ra − giờ vào) − phút nghỉ`.
- `regular_minutes = min(worked_minutes, 480)` → **làm mấy giờ tính bấy nhiêu** (6 giờ = 0,75 công).
- `overtime_minutes = max(worked_minutes − 480, 0)`: **luôn được ghi nhận** thành một dòng giờ làm thêm.
- Mỗi dòng giờ làm thêm có quyết định của quản lý/chủ:
  - `PENDING`: chờ quyết định (mặc định, **chưa vào lương**).
  - `PAID`: tính lương, kèm **hệ số** (ví dụ 1.0, 1.5, 2.0).
  - `UNPAID`: không tính lương (vẫn lưu để thống kê).
- Không cho chốt lương khi còn dòng giờ làm thêm `PENDING` của kỳ đó (phải quyết định hết).

### 3.7 Hoàn ứng chi tiêu (nhân viên bỏ tiền túi mua đồ)
Luồng chính:
1. Nhân viên tạo **đề nghị hoàn ứng**: nội dung, số tiền, ngày chi, (tùy chọn) gắn với phiếu sửa chữa, **đính kèm ảnh hóa đơn** (một hoặc nhiều ảnh). Trạng thái `SUBMITTED`.
2. Quản lý/chủ xem ảnh và thông tin, rồi:
   - **Duyệt** (`APPROVED`): khoản này được **cộng vào lương** của nhân viên ở kỳ lương đang mở.
   - **Từ chối** (`REJECTED`, bắt buộc nhập lý do): **không cộng** vào lương.
3. Nhân viên được thông báo kết quả. Nhân viên có thể hủy đề nghị khi còn `SUBMITTED`.

Luồng thay thế: nhân viên **không dùng phần mềm** → quản lý **tạo hộ và duyệt ngay trong một bước** (nguồn `MANAGER`, người tạo = quản lý, hệ thống ghi rõ để truy vết). Ảnh hóa đơn vẫn nên đính kèm nhưng không bắt buộc ở luồng này.

Quy tắc:
- Khoản đã duyệt gắn vào **kỳ lương đang mở của tháng duyệt**; khi kỳ đã chốt thì không duyệt/sửa/hủy được nữa (phải xử lý ở kỳ sau).
- Duyệt phải **idempotent** (bấm hai lần không cộng hai lần) và dùng optimistic locking.
- Khoản hoàn ứng đã duyệt ghi nhận thành **chi phí** (gắn phiếu nếu có) cho báo cáo lãi lỗ; **tiền thực chi từ quỹ** chỉ phát sinh khi lương được thanh toán.

### 3.8 Bảng lương
- **Kỳ lương theo tháng**: `OPEN` → `LOCKED` (đã chốt) → `PAID` (đã trả).
- Mỗi nhân viên một phiếu lương mỗi kỳ, gồm các dòng:

| Loại dòng | Dấu | Nguồn |
|---|---|---|
| `BASE` lương theo công | + | Chấm công đã xác nhận (với lương tháng: tối đa bằng công chuẩn) |
| `EXTRA_DAYS` công vượt công chuẩn | + | Chỉ nhân viên lương tháng, khi làm vượt công chuẩn |
| `OVERTIME` làm thêm | + | Giờ làm thêm quyết định `PAID` |
| `COMMISSION` hoa hồng | + | Phiếu đã hoàn thành (nếu bật) |
| `BONUS` thưởng | + | Điều chỉnh do quản lý nhập |
| `REIMBURSEMENT` hoàn ứng | + | Hoàn ứng đã duyệt |
| `PENALTY` phạt | − | Điều chỉnh do quản lý nhập |
| `ADVANCE` ứng lương | − | Điều chỉnh do quản lý nhập |

- Thực nhận = tổng các dòng.
- **Chốt lương** (`LOCKED`): hệ thống tính lại lần cuối, **lưu cứng (snapshot)** mức lương, số công, số tiền từng dòng; khóa công/giờ làm thêm/hoàn ứng của kỳ. Mở khóa chỉ chủ làm được, có lý do và ghi nhật ký.
- Khi `PAID`: sinh giao dịch chi trong sổ quỹ.
- Xuất bảng lương và phiếu lương từng người ra Excel/PDF.

#### Công thức tính
Gọi `công_thực_tế = Σ regular_minutes / 480` (đơn vị ngày). `công_chuẩn` là số công chuẩn của kỳ lương, **do quản lý/chủ tự đặt khi mở kỳ (26, 27… tùy tháng)**. Giá trị mặc định lấy từ cấu hình cửa hàng, có thể sửa cho cả kỳ và **ghi đè riêng cho từng nhân viên** nếu cần; số dùng để tính được lưu cứng khi chốt lương.

| Kiểu | Lương cơ bản | Đơn giá giờ để tính làm thêm |
|---|---|---|
| `MONTHLY` | `lương_tháng ÷ công_chuẩn × min(công_thực_tế, công_chuẩn)` | `lương_tháng ÷ công_chuẩn ÷ 8` |
| `DAILY` | `đơn_giá_ngày × công_thực_tế` | `đơn_giá_ngày ÷ 8` |
| `HOURLY` | `đơn_giá_giờ × (Σ regular_minutes ÷ 60)` | `đơn_giá_giờ` |

Lương làm thêm = `đơn_giá_giờ_quy_đổi × (phút_làm_thêm_PAID ÷ 60) × hệ_số`. Làm tròn `HALF_UP` về đồng **ở từng dòng**.

**Công vượt công chuẩn (chỉ `MONTHLY`)**: nếu `công_thực_tế > công_chuẩn` thì phần vượt được tính thêm thành dòng `EXTRA_DAYS` = `lương_tháng ÷ công_chuẩn × (công_thực_tế − công_chuẩn) × hệ_số` (hệ số mặc định **1,0**, đổi được). **Không đặt trần** số công hay số tiền. Tách thành dòng riêng để phiếu lương nhìn rõ phần vượt, tổng tiền vẫn bằng cách tính theo tỷ lệ công thực tế.

Ví dụ kiểm thử (dùng làm test case):
- `MONTHLY` 10.400.000đ, công chuẩn 26, đi làm 25,5 công → `400.000 × 25,5 = 10.200.000đ`. Làm thêm 2 giờ, hệ số 1,5 → `50.000 × 2 × 1,5 = 150.000đ`.
- `MONTHLY` 10.400.000đ, công chuẩn 26, đi làm 27 công → `BASE 10.400.000đ` + `EXTRA_DAYS 400.000 × 1 = 400.000đ` = `10.800.000đ`.
- `MONTHLY` 10.800.000đ, công chuẩn **27** (kỳ đặt 27) → đơn giá ngày `400.000đ`; đi làm 27 công → `10.800.000đ`, không có công vượt.
- `DAILY` 300.000đ, làm 6 giờ → `300.000 × 0,75 = 225.000đ`.
- `DAILY` 300.000đ, làm 10 giờ, quản lý duyệt 2 giờ làm thêm hệ số 1,5 → `300.000 + 37.500 × 2 × 1,5 = 412.500đ`.
- `HOURLY` 40.000đ, làm 5,5 giờ → `220.000đ`.
- Làm 10 giờ nhưng giờ làm thêm `UNPAID` → chỉ tính 8 giờ.

**Hoa hồng** (tùy chọn bật/tắt trong cấu hình): `% × tiền công của phiếu COMPLETED trong kỳ × tỷ lệ chia của thợ`. Chỉ tính phần tiền công, không tính tiền vật tư.

### 3.9 Mua vật tư và kho (giai đoạn sau)
- Danh mục vật tư (mã, tên, đơn vị, giá vốn, giá bán, tồn tối thiểu), nhà cung cấp.
- Phiếu mua hàng: nhà cung cấp, các dòng, ảnh hóa đơn, trả ngay hay ghi nợ; công nợ nhà cung cấp.
- Kho: nhập (từ phiếu mua), xuất (từ dòng vật tư trong phiếu sửa chữa), điều chỉnh kiểm kê; cảnh báo dưới tồn tối thiểu.
- Mọi biến động kho ghi vào `stock_movements`, tồn kho là kết quả có thể đối chiếu.

### 3.10 Sổ quỹ thu chi
- Hai quỹ: tiền mặt và ngân hàng. Mỗi giao dịch có hướng (thu/chi), số tiền, hạng mục, người ghi, tham chiếu (phiếu sửa chữa, phiếu mua hàng, kỳ lương…).
- Thu từ phiếu sửa chữa, chi từ mua hàng và trả lương **tự sinh** giao dịch; còn lại nhập tay (điện nước, thuê mặt bằng…).
- Số dư theo ngày/tháng; không xóa giao dịch, chỉ hủy bằng giao dịch đảo có lý do.

### 3.11 Báo cáo và Excel
- Dashboard: doanh thu tháng, số phiếu theo trạng thái, công nợ khách, công nợ nhà cung cấp, top thợ theo doanh thu.
- Báo cáo: lãi lỗ theo tháng/loại dịch vụ/thợ; dòng tiền; công làm việc theo nhân viên; công nợ.
- **Xuất Excel**: danh sách phiếu, bảng chấm công tháng, bảng lương, sổ quỹ, báo cáo tháng (lọc theo điều kiện, xuất dữ liệu lớn bằng streaming).
- **Nhập Excel**: danh sách khách hàng, danh mục vật tư; có bước xem trước, báo lỗi từng dòng, không nhập nếu có lỗi nghiêm trọng.

### 3.12 Thông báo
- Sự kiện: được gán phiếu mới, có hoàn ứng chờ duyệt, hoàn ứng được duyệt/từ chối, yêu cầu bổ sung công, giờ làm thêm chờ quyết định, sắp hết hạn bảo hành, tồn kho thấp.
- Lưu trong DB (có đếm chưa đọc, đánh dấu đã đọc) và đẩy **realtime** qua WebSocket khi người dùng đang mở ứng dụng; push điện thoại qua FCM ở giai đoạn Flutter.

### 3.13 Ghi chú và nhật ký
- Ghi chú gắn vào khách, phiếu, nhân viên.
- **Nhật ký hoạt động** (`audit_logs`): mọi thay đổi quan trọng (sửa công, duyệt hoàn ứng, chốt/mở khóa lương, đổi mức lương, hủy giao dịch) lưu người làm, thời điểm, giá trị trước/sau, lý do.

### 3.14 Cấu hình cửa hàng
Tên/địa chỉ/số điện thoại, ca chuẩn (giờ), công chuẩn mặc định của kỳ lương (sửa được khi mở từng kỳ), bật/tắt hoa hồng và tỷ lệ mặc định, bật/tắt bắt buộc ảnh/vị trí khi chấm công, hệ số làm thêm gợi ý, ngưỡng cảnh báo tồn kho.

## 4. Yêu cầu phi chức năng
- **Dữ liệu**: tiền lưu số nguyên đồng; không mất dữ liệu tài chính; sao lưu PostgreSQL định kỳ.
- **Hiệu năng**: mọi API danh sách phân trang, phản hồi dưới 300 ms ở bộ dữ liệu mẫu 200.000 phiếu / 300.000 bản ghi công (kiểm chứng bằng script seed và `EXPLAIN ANALYZE`).
- **Toàn vẹn**: ràng buộc unique/check ở database, không chỉ ở code; chống thao tác trùng (idempotent) cho duyệt, chốt lương, thu tiền.
- **Truy vết**: mọi thay đổi tài chính có nhật ký.
- **Giao diện**: tiếng Việt, dùng tốt trên điện thoại (thợ dùng ngoài hiện trường), định dạng tiền `1.234.000 ₫`, ngày `dd/MM/yyyy`.

## 5. Giả định và câu hỏi mở (cần chủ cửa hàng xác nhận)
Các điểm dưới đây **đang dùng giá trị mặc định**, cấu hình được. Nếu thực tế khác thì sửa tại đây trước khi làm.

1. ✅ **Đã chốt**: công chuẩn do chủ/quản lý tự đặt mỗi kỳ (26, 27… tùy tháng), mặc định lấy từ cấu hình; thời vụ không dùng công chuẩn mà trả theo ngày thỏa thuận.
2. ✅ **Đã chốt**: nhân viên `MONTHLY` làm vượt công chuẩn thì phần vượt được tính thêm (dòng `EXTRA_DAYS`), **không đặt trần**.
3. Nghỉ phép có lương (`LEAVE_PAID`) và nghỉ lễ (`HOLIDAY`): mặc định tính **1 công** cho `MONTHLY`, **0 công** cho `DAILY/HOURLY`.
4. Làm ngày Chủ nhật/ngày lễ có hệ số riêng không? Mặc định **không**, quản lý tự chọn hệ số ở bước quyết định giờ làm thêm.
5. Một ngày có thể chấm công nhiều ca (sáng/chiều) không? Mặc định **một bản ghi/ngày** (dùng "phút nghỉ" cho nghỉ trưa).
6. Hoàn ứng bị từ chối: nhân viên có được gửi lại không? Mặc định **được**, tạo đề nghị mới.
7. Có cần tính bảo hiểm/thuế thu nhập cá nhân không? Mặc định **không** (ngoài phạm vi, chỉ có thưởng/phạt/ứng).
8. Có cần xuất hóa đơn điện tử/kê khai thuế không? Mặc định **không** (đây là công cụ quản lý nội bộ, không thay phần mềm kế toán thuế).
