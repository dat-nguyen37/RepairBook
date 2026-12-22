package com.repairbook.attendance.api;

import com.repairbook.attendance.api.dto.AttendanceRequestPayload;
import com.repairbook.attendance.api.dto.AttendanceResponse;
import com.repairbook.attendance.api.dto.CheckInRequest;
import com.repairbook.attendance.api.dto.OvertimeDecisionRequest;
import com.repairbook.attendance.api.dto.UpsertAttendanceRequest;
import com.repairbook.attendance.application.AttendanceService;
import com.repairbook.attendance.domain.AttendanceStatus;
import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.security.SecurityContextHelper;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/v1/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;
    private final AttendanceMapper attendanceMapper;

    public AttendanceController(AttendanceService attendanceService, AttendanceMapper attendanceMapper) {
        this.attendanceService = attendanceService;
        this.attendanceMapper = attendanceMapper;
    }

    @PostMapping("/check-in")
    @ResponseStatus(HttpStatus.CREATED)
    public AttendanceResponse checkIn(@Valid @RequestBody(required = false) CheckInRequest request) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        String note = request != null ? request.note() : null;
        return attendanceMapper.toResponse(attendanceService.checkIn(note, currentUser));
    }

    @PostMapping("/check-out")
    public AttendanceResponse checkOut(@Valid @RequestBody(required = false) CheckInRequest.CheckOutRequest request) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        Integer breakMinutes = request != null ? request.breakMinutes() : 0;
        return attendanceMapper.toResponse(attendanceService.checkOut(breakMinutes, currentUser));
    }

    @GetMapping("/me")
    public List<AttendanceResponse> myMonthly(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return attendanceService.myMonthlyAttendance(month, currentUser)
                .stream()
                .map(attendanceMapper::toResponse)
                .toList();
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public AttendanceResponse submitRequest(@Valid @RequestBody AttendanceRequestPayload request) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        int breakMinutes = request.breakMinutes() != null ? request.breakMinutes() : 0;
        return attendanceMapper.toResponse(attendanceService.submitRequest(
                request.workDate(),
                request.checkInAt(),
                request.checkOutAt(),
                breakMinutes,
                request.reason(),
                currentUser
        ));
    }

    @GetMapping
    public PageResponse<AttendanceResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) AttendanceStatus status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var params = new PageRequestParams(page, size, sort, true);
        var result = attendanceService.list(from, to, employeeId, status, params, currentUser);
        return new PageResponse<>(
                result.items().stream().map(attendanceMapper::toResponse).toList(),
                result.page(),
                result.size(),
                result.totalItems(),
                result.totalPages()
        );
    }

    @PutMapping("/{employeeId}/{workDate}")
    public AttendanceResponse upsert(
            @PathVariable Long employeeId,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate workDate,
            @Valid @RequestBody UpsertAttendanceRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        int breakMinutes = request.breakMinutes() != null ? request.breakMinutes() : 0;
        return attendanceMapper.toResponse(attendanceService.upsertByManager(
                employeeId,
                workDate,
                request.dayType(),
                request.checkInAt(),
                request.checkOutAt(),
                breakMinutes,
                request.reason(),
                request.note(),
                request.version(),
                currentUser
        ));
    }

    @PostMapping("/bulk")
    public List<AttendanceResponse> bulk(@Valid @RequestBody UpsertAttendanceRequest.BulkAttendanceRequest request) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        int breakMinutes = request.breakMinutes() != null ? request.breakMinutes() : 0;
        return attendanceService.bulkRecord(
                        request.workDate(),
                        request.employeeIds(),
                        request.dayType(),
                        request.checkInAt(),
                        request.checkOutAt(),
                        breakMinutes,
                        request.note(),
                        currentUser
                ).stream()
                .map(attendanceMapper::toResponse)
                .toList();
    }

    @PostMapping("/{id}/approve")
    public AttendanceResponse approve(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) OvertimeDecisionRequest.ApproveAttendanceRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        String note = request != null ? request.note() : null;
        return attendanceMapper.toResponse(attendanceService.approveRequest(id, note, currentUser));
    }

    @PostMapping("/{id}/reject")
    public AttendanceResponse reject(
            @PathVariable Long id,
            @Valid @RequestBody OvertimeDecisionRequest.RejectAttendanceRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return attendanceMapper.toResponse(attendanceService.rejectRequest(id, request.reason(), currentUser));
    }
}
