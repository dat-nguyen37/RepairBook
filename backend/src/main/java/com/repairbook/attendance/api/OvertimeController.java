package com.repairbook.attendance.api;

import com.repairbook.attendance.api.dto.OvertimeDecisionRequest;
import com.repairbook.attendance.api.dto.OvertimeResponse;
import com.repairbook.attendance.application.AttendanceService;
import com.repairbook.attendance.domain.OvertimeDecision;
import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.security.SecurityContextHelper;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/overtime")
public class OvertimeController {

    private final AttendanceService attendanceService;
    private final AttendanceMapper attendanceMapper;

    public OvertimeController(AttendanceService attendanceService, AttendanceMapper attendanceMapper) {
        this.attendanceService = attendanceService;
        this.attendanceMapper = attendanceMapper;
    }

    @GetMapping
    public PageResponse<OvertimeResponse> list(
            @RequestParam(required = false) OvertimeDecision decision,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var params = new PageRequestParams(page, size, sort, true);
        var result = attendanceService.listOvertime(decision, employeeId, from, to, params, currentUser);
        return new PageResponse<>(
                result.items().stream().map(attendanceMapper::toOvertimeResponse).toList(),
                result.page(),
                result.size(),
                result.totalItems(),
                result.totalPages()
        );
    }

    @PostMapping("/{id}/decision")
    public OvertimeResponse decide(
            @PathVariable Long id,
            @Valid @RequestBody OvertimeDecisionRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return attendanceMapper.toOvertimeResponse(
                attendanceService.decideOvertime(id, request.decision(), request.multiplier(), request.note(), currentUser)
        );
    }
}
