package com.repairbook.payroll.api;

import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.security.SecurityContextHelper;
import com.repairbook.payroll.api.dto.PayrollDtos;
import com.repairbook.payroll.application.PayrollService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/payroll")
public class PayrollController {

    private final PayrollService payrollService;
    private final PayrollMapper mapper;

    public PayrollController(PayrollService payrollService, PayrollMapper mapper) {
        this.payrollService = payrollService;
        this.mapper = mapper;
    }

    @GetMapping("/periods")
    public PageResponse<PayrollDtos.PeriodResponse> listPeriods(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var result = payrollService.listPeriods(new PageRequestParams(page, size, null, true), currentUser);
        return new PageResponse<>(
                result.items().stream().map(mapper::toPeriodResponse).toList(),
                result.page(),
                result.size(),
                result.totalItems(),
                result.totalPages()
        );
    }

    @PostMapping("/periods")
    @ResponseStatus(HttpStatus.CREATED)
    public PayrollDtos.PeriodResponse createPeriod(@Valid @RequestBody PayrollDtos.CreatePeriodRequest req) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return mapper.toPeriodResponse(payrollService.createPeriod(
                req.year(),
                req.month(),
                req.standardWorkdays(),
                req.standardHours(),
                req.extraDayMultiplier(),
                currentUser
        ));
    }

    @PutMapping("/periods/{id}/standard-workdays")
    public PayrollDtos.PeriodResponse updateStandardWorkdays(
            @PathVariable Long id,
            @Valid @RequestBody PayrollDtos.UpdateWorkdaysRequest req
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return mapper.toPeriodResponse(
                payrollService.updateStandardWorkdays(id, req.standardWorkdays(), currentUser)
        );
    }

    @PutMapping("/periods/{id}/employees/{employeeId}/standard-workdays")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void overrideEmployeeWorkdays(
            @PathVariable Long id,
            @PathVariable Long employeeId,
            @Valid @RequestBody PayrollDtos.OverrideWorkdaysRequest req
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        payrollService.setEmployeeStandardWorkdaysOverride(id, employeeId, req.standardWorkdaysOverride(), currentUser);
    }

    @GetMapping("/periods/{id}/preview")
    public PayrollDtos.PayrollPreviewResponse preview(@PathVariable Long id) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return toPreviewResponse(payrollService.preview(id, currentUser));
    }

    @GetMapping("/periods/{id}/payslips/{employeeId}")
    public PayrollDtos.PayslipResponse getPayslip(@PathVariable Long id, @PathVariable Long employeeId) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return mapper.toPayslipResponse(payrollService.getPayslip(id, employeeId, currentUser));
    }

    @GetMapping("/periods/{id}/payslips/{employeeId}/pdf")
    public ResponseEntity<byte[]> downloadPayslipPdf(@PathVariable Long id, @PathVariable Long employeeId) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        byte[] pdf = payrollService.exportPayslipPdf(id, employeeId, currentUser);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"phieu-luong-" + id + "-" + employeeId + ".pdf\"")
                .body(pdf);
    }

    @GetMapping("/periods/{id}/export")
    public ResponseEntity<byte[]> exportCsv(@PathVariable Long id) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        byte[] csv = payrollService.exportPeriodCsv(id, currentUser);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"bang-luong-" + id + ".csv\"")
                .body(csv);
    }

    @PostMapping("/periods/{id}/adjustments")
    @ResponseStatus(HttpStatus.CREATED)
    public PayrollDtos.AdjustmentResponse addAdjustment(
            @PathVariable Long id,
            @Valid @RequestBody PayrollDtos.CreateAdjustmentRequest req
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return mapper.toAdjustmentResponse(payrollService.addAdjustment(
                id,
                req.employeeId(),
                req.type(),
                req.amount(),
                req.reason(),
                currentUser
        ));
    }

    @DeleteMapping("/adjustments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAdjustment(@PathVariable Long id) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        payrollService.deleteAdjustment(id, currentUser);
    }

    @PostMapping("/periods/{id}/lock")
    public PayrollDtos.PayrollPreviewResponse lock(@PathVariable Long id) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return toPreviewResponse(payrollService.lockPeriod(id, currentUser));
    }

    @PostMapping("/periods/{id}/unlock")
    public PayrollDtos.PeriodResponse unlock(
            @PathVariable Long id,
            @Valid @RequestBody PayrollDtos.UnlockPeriodRequest req
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return mapper.toPeriodResponse(payrollService.unlockPeriod(id, req.reason(), currentUser));
    }

    @PostMapping("/periods/{id}/pay")
    public PayrollDtos.PeriodResponse pay(@PathVariable Long id) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return mapper.toPeriodResponse(payrollService.markPaid(id, currentUser));
    }

    @GetMapping("/me/payslips")
    public List<PayrollDtos.PayslipResponse> myPayslips() {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return payrollService.myPayslips(currentUser).stream()
                .map(mapper::toPayslipResponse)
                .toList();
    }

    private PayrollDtos.PayrollPreviewResponse toPreviewResponse(PayrollService.PayrollPreviewResult r) {
        return new PayrollDtos.PayrollPreviewResponse(
                mapper.toPeriodResponse(r.period()),
                r.pendingOvertimeCount(),
                r.totalGross(),
                r.totalDeduction(),
                r.totalNet(),
                r.payslips().stream().map(mapper::toPayslipResponse).toList()
        );
    }
}
