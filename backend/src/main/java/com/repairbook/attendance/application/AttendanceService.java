package com.repairbook.attendance.application;

import com.repairbook.attendance.domain.AttendanceRecord;
import com.repairbook.attendance.domain.AttendanceSource;
import com.repairbook.attendance.domain.AttendanceStatus;
import com.repairbook.attendance.domain.DayType;
import com.repairbook.attendance.domain.OvertimeDecision;
import com.repairbook.attendance.domain.OvertimeEntry;
import com.repairbook.attendance.infrastructure.AttendanceRepository;
import com.repairbook.attendance.infrastructure.AttendanceSummaryProjection;
import com.repairbook.attendance.infrastructure.OvertimeRepository;
import com.repairbook.attendance.infrastructure.OvertimeSummaryProjection;
import com.repairbook.audit.application.AuditService;
import com.repairbook.common.error.BusinessException;
import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.paging.SortWhitelist;
import com.repairbook.common.security.CurrentUser;
import com.repairbook.employee.application.EmployeeService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AttendanceService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final SortWhitelist ATTENDANCE_SORT = SortWhitelist.ofMap(
            Map.of("workDate", "work_date", "employeeId", "employee_id", "status", "status"),
            Sort.by(Sort.Order.desc("work_date"), Sort.Order.asc("employee_id"))
    );

    private static final SortWhitelist OVERTIME_SORT = SortWhitelist.ofMap(
            Map.of("workDate", "work_date", "minutes", "minutes", "decision", "decision"),
            Sort.by(Sort.Order.desc("work_date"), Sort.Order.desc("id"))
    );

    private final AttendanceRepository attendanceRepository;
    private final OvertimeRepository overtimeRepository;
    private final EmployeeService employeeService;
    private final AuditService auditService;

    public AttendanceService(
            AttendanceRepository attendanceRepository,
            OvertimeRepository overtimeRepository,
            EmployeeService employeeService,
            AuditService auditService
    ) {
        this.attendanceRepository = attendanceRepository;
        this.overtimeRepository = overtimeRepository;
        this.employeeService = employeeService;
        this.auditService = auditService;
    }

    @Transactional
    public AttendanceRecord checkIn(String note, CurrentUser currentUser) {
        Long employeeId = requireOwnEmployeeId(currentUser);
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(VN_ZONE);

        if (attendanceRepository.findByEmployeeIdAndWorkDate(employeeId, today).isPresent()) {
            throw new BusinessException(
                    "ATTENDANCE_ALREADY_EXISTS",
                    "Bạn đã có bản ghi chấm công cho ngày hôm nay (" + today + ").",
                    HttpStatus.CONFLICT
            );
        }

        return attendanceRepository.save(new AttendanceRecord(
                employeeId,
                today,
                DayType.WORK,
                now,
                null,
                0,
                AttendanceSource.SELF,
                AttendanceStatus.CONFIRMED,
                null,
                trimToNull(note),
                currentUser.userId()
        ));
    }

    @Transactional
    public AttendanceRecord checkOut(Integer breakMinutes, CurrentUser currentUser) {
        Long employeeId = requireOwnEmployeeId(currentUser);
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(VN_ZONE);

        AttendanceRecord record = attendanceRepository.findByEmployeeIdAndWorkDate(employeeId, today)
                .orElseThrow(() -> new BusinessException(
                        "ATTENDANCE_NOT_CHECKED_IN",
                        "Bạn chưa bấm vào ca hôm nay nên chưa thể ra ca.",
                        HttpStatus.UNPROCESSABLE_ENTITY
                ));

        if (record.getCheckOutAt() != null) {
            throw new BusinessException(
                    "ATTENDANCE_ALREADY_CHECKED_OUT",
                    "Bạn đã chấm công ra ca hôm nay rồi.",
                    HttpStatus.CONFLICT
            );
        }

        int resolvedBreak = breakMinutes == null ? 0 : breakMinutes;
        if (resolvedBreak < 0) {
            throw new BusinessException("INVALID_BREAK_MINUTES", "Phút nghỉ không được âm.", HttpStatus.BAD_REQUEST);
        }

        Instant effectiveCheckOut = record.getCheckInAt() != null && !now.isAfter(record.getCheckInAt())
                ? record.getCheckInAt().plusSeconds(1)
                : now;
        record.checkOut(effectiveCheckOut, resolvedBreak, currentUser.userId());
        AttendanceRecord saved = attendanceRepository.saveAndFlush(record);
        syncOvertimeEntry(saved);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<AttendanceRecord> myMonthlyAttendance(YearMonth month, CurrentUser currentUser) {
        Long employeeId = requireOwnEmployeeId(currentUser);
        YearMonth targetMonth = month != null ? month : YearMonth.now(VN_ZONE);
        return attendanceRepository.findByEmployeeIdAndWorkDateBetweenOrderByWorkDateAsc(
                employeeId,
                targetMonth.atDay(1),
                targetMonth.atEndOfMonth()
        );
    }

    @Transactional
    public AttendanceRecord submitRequest(
            LocalDate workDate,
            Instant checkInAt,
            Instant checkOutAt,
            int breakMinutes,
            String reason,
            CurrentUser currentUser
    ) {
        Long employeeId = requireOwnEmployeeId(currentUser);
        validateWorkTimes(DayType.WORK, checkInAt, checkOutAt, breakMinutes);

        if (attendanceRepository.findByEmployeeIdAndWorkDate(employeeId, workDate).isPresent()) {
            throw new BusinessException(
                    "ATTENDANCE_ALREADY_EXISTS",
                    "Đã tồn tại bản ghi chấm công cho ngày " + workDate + ".",
                    HttpStatus.CONFLICT
            );
        }

        return attendanceRepository.save(new AttendanceRecord(
                employeeId,
                workDate,
                DayType.WORK,
                checkInAt,
                checkOutAt,
                breakMinutes,
                AttendanceSource.REQUEST,
                AttendanceStatus.PENDING,
                reason.trim(),
                null,
                currentUser.userId()
        ));
    }

    @Transactional(readOnly = true)
    public PageResponse<AttendanceView> list(
            LocalDate from,
            LocalDate to,
            Long employeeId,
            AttendanceStatus status,
            PageRequestParams pageParams,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        Pageable pageable = pageParams.toPageable(ATTENDANCE_SORT);
        Page<AttendanceView> page = attendanceRepository.searchSummaries(
                from,
                to,
                employeeId,
                status == null ? null : status.name(),
                pageable
        ).map(this::toAttendanceView);
        return PageResponse.from(page);
    }

    @Transactional
    public AttendanceRecord upsertByManager(
            Long employeeId,
            LocalDate workDate,
            DayType dayType,
            Instant checkInAt,
            Instant checkOutAt,
            int breakMinutes,
            String reason,
            String note,
            Long expectedVersion,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        if (!employeeService.existsById(employeeId)) {
            throw new BusinessException(
                    "EMPLOYEE_NOT_FOUND",
                    "Không tìm thấy nhân viên có mã #" + employeeId + ".",
                    HttpStatus.NOT_FOUND
            );
        }
        validateWorkTimes(dayType, checkInAt, checkOutAt, breakMinutes);

        var existingOpt = attendanceRepository.findByEmployeeIdAndWorkDate(employeeId, workDate);
        if (existingOpt.isPresent()) {
            AttendanceRecord existing = existingOpt.get();
            if (expectedVersion != null && existing.getVersion() != expectedVersion) {
                throw new BusinessException(
                        "OPTIMISTIC_LOCK_CONFLICT",
                        "Bản ghi công đã bị thay đổi bởi người khác. Vui lòng tải lại.",
                        HttpStatus.CONFLICT
                );
            }
            String trimmedReason = trimToNull(reason);
            if (trimmedReason == null) {
                throw new BusinessException(
                        "EDIT_REASON_REQUIRED",
                        "Sửa bản ghi chấm công bắt buộc phải nhập lý do.",
                        HttpStatus.BAD_REQUEST
                );
            }
            Map<String, Object> before = attendanceSnapshot(existing);
            existing.updateByManager(dayType, checkInAt, checkOutAt, breakMinutes, trimToNull(note), currentUser.userId());
            AttendanceRecord saved = attendanceRepository.saveAndFlush(existing);
            syncOvertimeEntry(saved);

            auditService.record(
                    currentUser.userId(),
                    "ATTENDANCE_UPDATED",
                    "ATTENDANCE",
                    saved.getId(),
                    before,
                    attendanceSnapshot(saved),
                    trimmedReason
            );
            return saved;
        }

        AttendanceRecord created = attendanceRepository.saveAndFlush(new AttendanceRecord(
                employeeId,
                workDate,
                dayType,
                checkInAt,
                checkOutAt,
                breakMinutes,
                AttendanceSource.MANAGER,
                AttendanceStatus.CONFIRMED,
                null,
                trimToNull(note),
                currentUser.userId()
        ));
        syncOvertimeEntry(created);

        auditService.record(
                currentUser.userId(),
                "ATTENDANCE_CREATED_BY_MANAGER",
                "ATTENDANCE",
                created.getId(),
                null,
                attendanceSnapshot(created),
                trimToNull(reason)
        );
        return created;
    }

    @Transactional
    public List<AttendanceRecord> bulkRecord(
            LocalDate workDate,
            List<Long> employeeIds,
            DayType dayType,
            Instant checkInAt,
            Instant checkOutAt,
            int breakMinutes,
            String note,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        validateWorkTimes(dayType, checkInAt, checkOutAt, breakMinutes);
        return employeeIds.stream()
                .distinct()
                .map(empId -> upsertByManager(
                        empId, workDate, dayType, checkInAt, checkOutAt, breakMinutes,
                        "Ghi công hàng loạt", note, null, currentUser
                ))
                .toList();
    }

    @Transactional
    public AttendanceRecord approveRequest(Long id, String note, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        AttendanceRecord record = findAttendanceOrThrow(id);
        if (record.getStatus() != AttendanceStatus.PENDING) {
            throw new BusinessException(
                    "ATTENDANCE_NOT_PENDING",
                    "Chỉ có thể duyệt yêu cầu chấm công đang ở trạng thái chờ duyệt.",
                    HttpStatus.CONFLICT
            );
        }
        Map<String, Object> before = attendanceSnapshot(record);
        record.approve(currentUser.userId(), trimToNull(note));
        AttendanceRecord saved = attendanceRepository.saveAndFlush(record);
        syncOvertimeEntry(saved);

        auditService.record(
                currentUser.userId(),
                "ATTENDANCE_APPROVED",
                "ATTENDANCE",
                saved.getId(),
                before,
                attendanceSnapshot(saved),
                trimToNull(note)
        );
        return saved;
    }

    @Transactional
    public AttendanceRecord rejectRequest(Long id, String reason, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        String trimmedReason = trimToNull(reason);
        if (trimmedReason == null) {
            throw new BusinessException(
                    "REJECT_REASON_REQUIRED",
                    "Từ chối yêu cầu chấm công bắt buộc phải nhập lý do.",
                    HttpStatus.BAD_REQUEST
            );
        }
        AttendanceRecord record = findAttendanceOrThrow(id);
        if (record.getStatus() != AttendanceStatus.PENDING) {
            throw new BusinessException(
                    "ATTENDANCE_NOT_PENDING",
                    "Chỉ có thể từ chối yêu cầu chấm công đang ở trạng thái chờ duyệt.",
                    HttpStatus.CONFLICT
            );
        }
        Map<String, Object> before = attendanceSnapshot(record);
        record.reject(currentUser.userId(), trimmedReason);
        AttendanceRecord saved = attendanceRepository.saveAndFlush(record);

        auditService.record(
                currentUser.userId(),
                "ATTENDANCE_REJECTED",
                "ATTENDANCE",
                saved.getId(),
                before,
                attendanceSnapshot(saved),
                trimmedReason
        );
        return saved;
    }

    @Transactional(readOnly = true)
    public PageResponse<OvertimeView> listOvertime(
            OvertimeDecision decision,
            Long employeeId,
            LocalDate from,
            LocalDate to,
            PageRequestParams pageParams,
            CurrentUser currentUser
    ) {
        Long effectiveEmployeeId = currentUser.isManagerOrOwner()
                ? employeeId
                : requireOwnEmployeeId(currentUser);
        Pageable pageable = pageParams.toPageable(OVERTIME_SORT);
        Page<OvertimeView> page = overtimeRepository.searchSummaries(
                decision == null ? null : decision.name(),
                effectiveEmployeeId,
                from,
                to,
                pageable
        ).map(this::toOvertimeView);
        return PageResponse.from(page);
    }

    @Transactional
    public OvertimeEntry decideOvertime(
            Long id,
            OvertimeDecision decision,
            BigDecimal multiplier,
            String note,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        if (decision != OvertimeDecision.PAID && decision != OvertimeDecision.UNPAID) {
            throw new BusinessException(
                    "INVALID_OVERTIME_DECISION",
                    "Quyết định giờ làm thêm chỉ hỗ trợ PAID hoặc UNPAID.",
                    HttpStatus.BAD_REQUEST
            );
        }
        if (decision == OvertimeDecision.PAID && (multiplier == null || multiplier.compareTo(BigDecimal.ZERO) <= 0)) {
            throw new BusinessException(
                    "OVERTIME_MULTIPLIER_REQUIRED",
                    "Khi duyệt tính lương giờ làm thêm (PAID) bắt buộc nhập hệ số lớn hơn 0.",
                    HttpStatus.BAD_REQUEST
            );
        }

        OvertimeEntry entry = overtimeRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "OVERTIME_NOT_FOUND",
                        "Không tìm thấy dòng giờ làm thêm #" + id + ".",
                        HttpStatus.NOT_FOUND
                ));

        Map<String, Object> before = Map.of(
                "decision", entry.getDecision().name(),
                "multiplier", entry.getMultiplier() != null ? entry.getMultiplier().toPlainString() : ""
        );
        entry.decide(decision, multiplier, currentUser.userId(), trimToNull(note));
        OvertimeEntry saved = overtimeRepository.save(entry);

        auditService.record(
                currentUser.userId(),
                "OVERTIME_DECIDED",
                "OVERTIME",
                saved.getId(),
                before,
                Map.of(
                        "decision", saved.getDecision().name(),
                        "multiplier", saved.getMultiplier() != null ? saved.getMultiplier().toPlainString() : "",
                        "minutes", saved.getMinutes()
                ),
                trimToNull(note)
        );
        return saved;
    }

    private void syncOvertimeEntry(AttendanceRecord record) {
        if (record.getStatus() == AttendanceStatus.CONFIRMED && record.getOvertimeMinutes() > 0) {
            var existingOpt = overtimeRepository.findByAttendanceId(record.getId());
            if (existingOpt.isPresent()) {
                OvertimeEntry entry = existingOpt.get();
                entry.updateMinutes(record.getOvertimeMinutes());
                overtimeRepository.save(entry);
            } else {
                overtimeRepository.save(new OvertimeEntry(
                        record.getId(),
                        record.getEmployeeId(),
                        record.getWorkDate(),
                        record.getOvertimeMinutes()
                ));
            }
        } else {
            overtimeRepository.deleteByAttendanceId(record.getId());
        }
    }

    private void validateWorkTimes(DayType dayType, Instant checkInAt, Instant checkOutAt, int breakMinutes) {
        if (breakMinutes < 0) {
            throw new BusinessException("INVALID_BREAK_MINUTES", "Phút nghỉ không được âm.", HttpStatus.BAD_REQUEST);
        }
        if (dayType == DayType.WORK && checkInAt != null && checkOutAt != null && !checkOutAt.isAfter(checkInAt)) {
            throw new BusinessException(
                    "INVALID_SHIFT_TIMES",
                    "Giờ ra ca phải lớn hơn giờ vào ca.",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private Long requireOwnEmployeeId(CurrentUser currentUser) {
        if (currentUser.employeeId() == null) {
            throw new BusinessException(
                    "EMPLOYEE_PROFILE_REQUIRED",
                    "Tài khoản của bạn chưa được gắn với hồ sơ nhân viên để chấm công.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }
        return currentUser.employeeId();
    }

    private void requireManagerOrOwner(CurrentUser currentUser) {
        if (!currentUser.isManagerOrOwner()) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Chỉ chủ cửa hàng hoặc quản lý mới được thực hiện thao tác này.",
                    HttpStatus.FORBIDDEN
            );
        }
    }

    private AttendanceRecord findAttendanceOrThrow(Long id) {
        return attendanceRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "ATTENDANCE_NOT_FOUND",
                        "Không tìm thấy bản ghi chấm công #" + id + ".",
                        HttpStatus.NOT_FOUND
                ));
    }

    private AttendanceView toAttendanceView(AttendanceSummaryProjection p) {
        return new AttendanceView(
                p.getId(), p.getEmployeeId(), p.getEmployeeCode(), p.getEmployeeName(),
                p.getWorkDate(), p.getDayType(), p.getCheckInAt(), p.getCheckOutAt(),
                p.getBreakMinutes(), p.getWorkedMinutes(), p.getRegularMinutes(), p.getOvertimeMinutes(),
                p.getSource(), p.getStatus(), p.getRequestReason(), p.getNote(), p.getVersion()
        );
    }

    private OvertimeView toOvertimeView(OvertimeSummaryProjection p) {
        return new OvertimeView(
                p.getId(), p.getAttendanceId(), p.getEmployeeId(), p.getEmployeeCode(), p.getEmployeeName(),
                p.getWorkDate(), p.getMinutes(), p.getDecision(), p.getMultiplier(), p.getDecidedAt(), p.getNote()
        );
    }

    private Map<String, Object> attendanceSnapshot(AttendanceRecord r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("employeeId", r.getEmployeeId());
        map.put("workDate", r.getWorkDate().toString());
        map.put("dayType", r.getDayType().name());
        map.put("checkInAt", r.getCheckInAt() != null ? r.getCheckInAt().toString() : null);
        map.put("checkOutAt", r.getCheckOutAt() != null ? r.getCheckOutAt().toString() : null);
        map.put("breakMinutes", r.getBreakMinutes());
        map.put("workedMinutes", r.getWorkedMinutes());
        map.put("regularMinutes", r.getRegularMinutes());
        map.put("overtimeMinutes", r.getOvertimeMinutes());
        map.put("status", r.getStatus().name());
        return map;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

