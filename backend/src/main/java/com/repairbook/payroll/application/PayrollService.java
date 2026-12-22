package com.repairbook.payroll.application;

import com.repairbook.audit.application.AuditService;
import com.repairbook.common.error.BusinessException;
import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.security.CurrentUser;
import com.repairbook.employee.application.EmployeeService;
import com.repairbook.employee.domain.PayType;
import com.repairbook.payroll.domain.AdjustmentType;
import com.repairbook.payroll.domain.PayrollAdjustment;
import com.repairbook.payroll.domain.PayrollCalculator;
import com.repairbook.payroll.domain.PayrollPeriod;
import com.repairbook.payroll.domain.PayrollPeriodEmployee;
import com.repairbook.payroll.domain.PayrollPeriodStatus;
import com.repairbook.payroll.domain.Payslip;
import com.repairbook.payroll.domain.PayslipLine;
import com.repairbook.payroll.infrastructure.PayrollAdjustmentRepository;
import com.repairbook.payroll.infrastructure.PayrollDataAggregator;
import com.repairbook.payroll.infrastructure.PayrollPeriodEmployeeRepository;
import com.repairbook.payroll.infrastructure.PayrollPeriodRepository;
import com.repairbook.payroll.infrastructure.PayslipLineRepository;
import com.repairbook.payroll.infrastructure.PayslipPdfGenerator;
import com.repairbook.payroll.infrastructure.PayslipRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PayrollService {

    private static final long ADVISORY_LOCK_NAMESPACE = 500_000_000L;

    public record PayrollPreviewResult(
            PayrollPeriod period,
            long pendingOvertimeCount,
            long totalGross,
            long totalDeduction,
            long totalNet,
            List<PayslipDetailView> payslips
    ) {
    }

    private final PayrollPeriodRepository periodRepository;
    private final PayrollPeriodEmployeeRepository periodEmployeeRepository;
    private final PayrollAdjustmentRepository adjustmentRepository;
    private final PayslipRepository payslipRepository;
    private final PayslipLineRepository payslipLineRepository;
    private final PayrollDataAggregator aggregator;
    private final PayrollCalculator calculator;
    private final PayslipPdfGenerator pdfGenerator;
    private final EmployeeService employeeService;
    private final AuditService auditService;

    public PayrollService(
            PayrollPeriodRepository periodRepository,
            PayrollPeriodEmployeeRepository periodEmployeeRepository,
            PayrollAdjustmentRepository adjustmentRepository,
            PayslipRepository payslipRepository,
            PayslipLineRepository payslipLineRepository,
            PayrollDataAggregator aggregator,
            PayrollCalculator calculator,
            PayslipPdfGenerator pdfGenerator,
            EmployeeService employeeService,
            AuditService auditService
    ) {
        this.periodRepository = periodRepository;
        this.periodEmployeeRepository = periodEmployeeRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.payslipRepository = payslipRepository;
        this.payslipLineRepository = payslipLineRepository;
        this.aggregator = aggregator;
        this.calculator = calculator;
        this.pdfGenerator = pdfGenerator;
        this.employeeService = employeeService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<PayrollPeriod> listPeriods(PageRequestParams params, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        Page<PayrollPeriod> page = periodRepository.findAllByOrderByYearDescMonthDesc(
                PageRequest.of(params.resolvedPage(), params.resolvedSize())
        );
        return PageResponse.from(page);
    }

    @Transactional
    public PayrollPeriod createPeriod(
            int year,
            int month,
            BigDecimal standardWorkdays,
            BigDecimal standardHours,
            BigDecimal extraDayMultiplier,
            CurrentUser currentUser
    ) {
        requireOwner(currentUser);
        if (periodRepository.findByYearAndMonth(year, month).isPresent()) {
            throw new BusinessException(
                    "PAYROLL_PERIOD_EXISTS",
                    "Kỳ lương tháng " + month + "/" + year + " đã tồn tại.",
                    HttpStatus.CONFLICT
            );
        }
        BigDecimal workdays = standardWorkdays != null ? standardWorkdays : BigDecimal.valueOf(26.0);
        PayrollPeriod saved = periodRepository.saveAndFlush(new PayrollPeriod(
                year,
                month,
                workdays,
                standardHours != null ? standardHours : BigDecimal.valueOf(8.0),
                extraDayMultiplier != null ? extraDayMultiplier : BigDecimal.ONE,
                currentUser.userId()
        ));
        auditService.record(
                currentUser.userId(),
                "PAYROLL_PERIOD_CREATED",
                "PAYROLL_PERIOD",
                saved.getId(),
                null,
                periodSnapshot(saved),
                null
        );
        return saved;
    }

    @Transactional
    public PayrollPeriod updateStandardWorkdays(Long periodId, BigDecimal standardWorkdays, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        PayrollPeriod period = findPeriodOrThrow(periodId);
        requirePeriodOpen(period);
        Map<String, Object> before = periodSnapshot(period);
        period.updateStandardWorkdays(standardWorkdays, currentUser.userId());
        PayrollPeriod saved = periodRepository.saveAndFlush(period);
        auditService.record(
                currentUser.userId(),
                "PAYROLL_STANDARD_WORKDAYS_UPDATED",
                "PAYROLL_PERIOD",
                saved.getId(),
                before,
                periodSnapshot(saved),
                null
        );
        return saved;
    }

    @Transactional
    public void setEmployeeStandardWorkdaysOverride(
            Long periodId,
            Long employeeId,
            BigDecimal standardWorkdaysOverride,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        PayrollPeriod period = findPeriodOrThrow(periodId);
        requirePeriodOpen(period);
        if (!employeeService.existsById(employeeId)) {
            throw new BusinessException("EMPLOYEE_NOT_FOUND", "Không tìm thấy nhân viên #" + employeeId + ".", HttpStatus.NOT_FOUND);
        }
        var key = new PayrollPeriodEmployee.Id(periodId, employeeId);
        if (standardWorkdaysOverride == null) {
            periodEmployeeRepository.deleteById(key);
        } else {
            PayrollPeriodEmployee entry = periodEmployeeRepository.findById(key)
                    .orElseGet(() -> new PayrollPeriodEmployee(periodId, employeeId, standardWorkdaysOverride));
            entry.setStandardWorkdaysOverride(standardWorkdaysOverride);
            periodEmployeeRepository.save(entry);
        }
    }

    @Transactional
    public PayrollAdjustment addAdjustment(
            Long periodId,
            Long employeeId,
            AdjustmentType type,
            long amount,
            String reason,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        PayrollPeriod period = findPeriodOrThrow(periodId);
        requirePeriodOpen(period);
        if (!employeeService.existsById(employeeId)) {
            throw new BusinessException("EMPLOYEE_NOT_FOUND", "Không tìm thấy nhân viên #" + employeeId + ".", HttpStatus.NOT_FOUND);
        }
        PayrollAdjustment saved = adjustmentRepository.save(new PayrollAdjustment(
                periodId,
                employeeId,
                type,
                amount,
                reason.trim(),
                currentUser.userId()
        ));
        auditService.record(
                currentUser.userId(),
                "PAYROLL_ADJUSTMENT_ADDED",
                "PAYROLL_ADJUSTMENT",
                saved.getId(),
                null,
                Map.of("periodId", periodId, "employeeId", employeeId, "type", type.name(), "amount", amount),
                reason.trim()
        );
        return saved;
    }

    @Transactional
    public void deleteAdjustment(Long adjustmentId, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        PayrollAdjustment adj = adjustmentRepository.findById(adjustmentId)
                .orElseThrow(() -> new BusinessException(
                        "ADJUSTMENT_NOT_FOUND",
                        "Không tìm thấy khoản điều chỉnh #" + adjustmentId + ".",
                        HttpStatus.NOT_FOUND
                ));
        PayrollPeriod period = findPeriodOrThrow(adj.getPeriodId());
        requirePeriodOpen(period);
        adjustmentRepository.delete(adj);
        auditService.record(
                currentUser.userId(),
                "PAYROLL_ADJUSTMENT_DELETED",
                "PAYROLL_ADJUSTMENT",
                adjustmentId,
                Map.of("periodId", adj.getPeriodId(), "employeeId", adj.getEmployeeId(), "type", adj.getType().name(), "amount", adj.getAmount()),
                null,
                null
        );
    }

    @Transactional(readOnly = true)
    public PayrollPreviewResult preview(Long periodId, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        PayrollPeriod period = findPeriodOrThrow(periodId);
        YearMonth ym = period.yearMonth();
        long pendingOt = aggregator.countPendingOvertime(ym.atDay(1), ym.atEndOfMonth());

        List<PayslipDetailView> views = period.getStatus() == PayrollPeriodStatus.OPEN
                ? computeLivePayslips(period)
                : loadSnapshotPayslips(period);

        long totalGross = views.stream().mapToLong(PayslipDetailView::grossAmount).sum();
        long totalDeduction = views.stream().mapToLong(PayslipDetailView::deductionAmount).sum();
        long totalNet = views.stream().mapToLong(PayslipDetailView::netAmount).sum();
        return new PayrollPreviewResult(period, pendingOt, totalGross, totalDeduction, totalNet, views);
    }

    @Transactional(readOnly = true)
    public PayslipDetailView getPayslip(Long periodId, Long employeeId, CurrentUser currentUser) {
        PayrollPeriod period = findPeriodOrThrow(periodId);
        if (!currentUser.isManagerOrOwner()) {
            Long ownEmpId = requireOwnEmployeeId(currentUser);
            if (!ownEmpId.equals(employeeId)) {
                throw new BusinessException("ACCESS_DENIED", "Bạn chỉ có thể xem phiếu lương của chính mình.", HttpStatus.FORBIDDEN);
            }
            if (period.getStatus() == PayrollPeriodStatus.OPEN) {
                throw new BusinessException("PAYSLIP_NOT_LOCKED", "Phiếu lương tháng này chưa được chốt.", HttpStatus.FORBIDDEN);
            }
        }

        if (period.getStatus() == PayrollPeriodStatus.OPEN) {
            return computeLivePayslips(period).stream()
                    .filter(v -> v.employeeId().equals(employeeId))
                    .findFirst()
                    .orElseThrow(() -> new BusinessException("PAYSLIP_NOT_FOUND", "Không tìm thấy phiếu lương cho nhân viên này.", HttpStatus.NOT_FOUND));
        }

        Payslip slip = payslipRepository.findByPeriodIdAndEmployeeId(periodId, employeeId)
                .orElseThrow(() -> new BusinessException("PAYSLIP_NOT_FOUND", "Không tìm thấy phiếu lương đã chốt cho nhân viên này.", HttpStatus.NOT_FOUND));
        Map<Long, String[]> briefs = aggregator.findEmployeeBriefsByIds(List.of(employeeId));
        String[] brief = briefs.getOrDefault(employeeId, new String[]{"", ""});
        List<PayslipLine> lines = payslipLineRepository.findByPayslipIdOrderByIdAsc(slip.getId());
        return toSnapshotView(period, slip, brief[0], brief[1], lines);
    }

    @Transactional(readOnly = true)
    public List<PayslipDetailView> myPayslips(CurrentUser currentUser) {
        Long employeeId = requireOwnEmployeeId(currentUser);
        List<Payslip> slips = payslipRepository.findByEmployeeIdOrderByPeriodIdDesc(employeeId);
        if (slips.isEmpty()) {
            return List.of();
        }
        Map<Long, PayrollPeriod> periods = periodRepository.findAllById(
                slips.stream().map(Payslip::getPeriodId).toList()
        ).stream().collect(Collectors.toMap(PayrollPeriod::getId, p -> p));

        Map<Long, List<PayslipLine>> linesByPayslip = payslipLineRepository.findByPayslipIdInOrderByIdAsc(
                slips.stream().map(Payslip::getId).toList()
        ).stream().collect(Collectors.groupingBy(PayslipLine::getPayslipId));

        Map<Long, String[]> briefs = aggregator.findEmployeeBriefsByIds(List.of(employeeId));
        String[] brief = briefs.getOrDefault(employeeId, new String[]{"", ""});

        List<PayslipDetailView> result = new ArrayList<>();
        for (Payslip slip : slips) {
            PayrollPeriod period = periods.get(slip.getPeriodId());
            if (period != null) {
                result.add(toSnapshotView(
                        period,
                        slip,
                        brief[0],
                        brief[1],
                        linesByPayslip.getOrDefault(slip.getId(), List.of())
                ));
            }
        }
        return result;
    }

    @Transactional
    public PayrollPreviewResult lockPeriod(Long periodId, CurrentUser currentUser) {
        requireOwner(currentUser);
        // Advisory lock theo kỳ lương để chống chốt đồng thời hai lần
        periodRepository.acquireAdvisoryLock(ADVISORY_LOCK_NAMESPACE + periodId);

        PayrollPeriod period = findPeriodOrThrow(periodId);
        // Idempotent: nếu đã LOCKED thì trả kết quả snapshot hiện có, không tạo trùng
        if (period.getStatus() == PayrollPeriodStatus.LOCKED) {
            return preview(periodId, currentUser);
        }
        if (period.getStatus() == PayrollPeriodStatus.PAID) {
            throw new BusinessException("PAYROLL_PERIOD_ALREADY_PAID", "Kỳ lương này đã thanh toán.", HttpStatus.CONFLICT);
        }

        YearMonth ym = period.yearMonth();
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();

        long pendingOt = aggregator.countPendingOvertime(from, to);
        if (pendingOt > 0) {
            throw new BusinessException(
                    "PENDING_OVERTIME_EXISTS",
                    "Còn " + pendingOt + " dòng giờ làm thêm chờ quyết định trong tháng "
                            + period.getMonth() + "/" + period.getYear()
                            + ". Vui lòng quyết định hết trước khi chốt lương.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        // Gắn các khoản hoàn ứng đã duyệt trong tháng (chưa gắn kỳ) vào kỳ này
        aggregator.attachUnlinkedApprovedExpensesToPeriod(periodId, from, to);

        List<PayslipDetailView> computed = computeLivePayslips(period);
        Map<String, Object> before = periodSnapshot(period);

        period.lock(currentUser.userId());
        periodRepository.saveAndFlush(period);

        List<Payslip> savedSlips = new ArrayList<>();
        for (PayslipDetailView v : computed) {
            Payslip slip = payslipRepository.saveAndFlush(new Payslip(
                    period.getId(),
                    v.employeeId(),
                    v.payType(),
                    v.rateAmount(),
                    v.standardWorkdays(),
                    v.regularMinutes(),
                    v.paidOvertimeMinutes(),
                    v.grossAmount(),
                    v.deductionAmount(),
                    v.netAmount(),
                    "LOCKED"
            ));
            savedSlips.add(slip);
            List<PayslipLine> lines = v.lines().stream()
                    .map(l -> new PayslipLine(
                            slip.getId(),
                            l.lineType(),
                            l.description(),
                            l.quantity(),
                            l.unitAmount(),
                            l.amount(),
                            l.refType(),
                            l.refId()
                    ))
                    .toList();
            payslipLineRepository.saveAll(lines);
        }

        auditService.record(
                currentUser.userId(),
                "PAYROLL_PERIOD_LOCKED",
                "PAYROLL_PERIOD",
                period.getId(),
                before,
                Map.of(
                        "status", period.getStatus().name(),
                        "payslipCount", savedSlips.size(),
                        "totalNet", computed.stream().mapToLong(PayslipDetailView::netAmount).sum()
                ),
                null
        );

        return preview(periodId, currentUser);
    }

    @Transactional
    public PayrollPeriod unlockPeriod(Long periodId, String reason, CurrentUser currentUser) {
        requireOwner(currentUser);
        String trimmedReason = reason == null ? "" : reason.trim();
        if (trimmedReason.isEmpty()) {
            throw new BusinessException("UNLOCK_REASON_REQUIRED", "Mở khóa kỳ lương bắt buộc phải nhập lý do.", HttpStatus.BAD_REQUEST);
        }
        periodRepository.acquireAdvisoryLock(ADVISORY_LOCK_NAMESPACE + periodId);
        PayrollPeriod period = findPeriodOrThrow(periodId);
        if (period.getStatus() != PayrollPeriodStatus.LOCKED) {
            throw new BusinessException(
                    "PAYROLL_PERIOD_NOT_LOCKED",
                    "Chỉ có thể mở khóa kỳ lương đang ở trạng thái đã chốt (LOCKED).",
                    HttpStatus.CONFLICT
            );
        }
        Map<String, Object> before = periodSnapshot(period);
        payslipRepository.deleteByPeriodId(periodId);
        period.unlock(currentUser.userId());
        PayrollPeriod saved = periodRepository.saveAndFlush(period);

        auditService.record(
                currentUser.userId(),
                "PAYROLL_PERIOD_UNLOCKED",
                "PAYROLL_PERIOD",
                saved.getId(),
                before,
                periodSnapshot(saved),
                trimmedReason
        );
        return saved;
    }

    @Transactional
    public PayrollPeriod markPaid(Long periodId, CurrentUser currentUser) {
        requireOwner(currentUser);
        periodRepository.acquireAdvisoryLock(ADVISORY_LOCK_NAMESPACE + periodId);
        PayrollPeriod period = findPeriodOrThrow(periodId);
        if (period.getStatus() == PayrollPeriodStatus.PAID) {
            return period;
        }
        if (period.getStatus() != PayrollPeriodStatus.LOCKED) {
            throw new BusinessException(
                    "PAYROLL_PERIOD_NOT_LOCKED",
                    "Chỉ có thể đánh dấu đã trả khi kỳ lương đã chốt (LOCKED).",
                    HttpStatus.CONFLICT
            );
        }
        Map<String, Object> before = periodSnapshot(period);
        period.markPaid(currentUser.userId());
        PayrollPeriod saved = periodRepository.saveAndFlush(period);

        List<Payslip> slips = payslipRepository.findByPeriodIdOrderByEmployeeIdAsc(periodId);
        slips.forEach(Payslip::markPaid);
        payslipRepository.saveAll(slips);

        auditService.record(
                currentUser.userId(),
                "PAYROLL_PERIOD_PAID",
                "PAYROLL_PERIOD",
                saved.getId(),
                before,
                periodSnapshot(saved),
                null
        );
        return saved;
    }

    @Transactional(readOnly = true)
    public byte[] exportPayslipPdf(Long periodId, Long employeeId, CurrentUser currentUser) {
        PayslipDetailView detail = getPayslip(periodId, employeeId, currentUser);
        return pdfGenerator.generate(detail);
    }

    @Transactional(readOnly = true)
    public byte[] exportPeriodCsv(Long periodId, CurrentUser currentUser) {
        PayrollPreviewResult data = preview(periodId, currentUser);
        StringBuilder sb = new StringBuilder("\uFEFF"); // UTF-8 BOM cho Excel tiếng Việt
        sb.append("Mã NV,Họ tên,Kiểu lương,Mức lương,Công chuẩn,Phút công,Phút tăng ca,Tổng thu nhập,Khấu trừ,Thực nhận,Trạng thái\n");
        for (PayslipDetailView p : data.payslips()) {
            sb.append(csv(p.employeeCode())).append(',')
                    .append(csv(p.employeeName())).append(',')
                    .append(csv(formatPayTypeVi(p.payType()))).append(',')
                    .append(p.rateAmount()).append(',')
                    .append(p.standardWorkdays().stripTrailingZeros().toPlainString()).append(',')
                    .append(p.regularMinutes()).append(',')
                    .append(p.paidOvertimeMinutes()).append(',')
                    .append(p.grossAmount()).append(',')
                    .append(p.deductionAmount()).append(',')
                    .append(p.netAmount()).append(',')
                    .append(csv(formatPayslipStatusVi(p.status()))).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String formatPayTypeVi(PayType payType) {
        if (payType == null) return "";
        return switch (payType) {
            case MONTHLY -> "Theo tháng";
            case DAILY -> "Theo ngày";
            case HOURLY -> "Theo giờ";
        };
    }

    private String formatPayslipStatusVi(String status) {
        if (status == null) return "";
        return switch (status) {
            case "PREVIEW" -> "Tạm tính";
            case "LOCKED" -> "Đã chốt";
            case "PAID" -> "Đã trả lương";
            default -> status;
        };
    }

    private List<PayslipDetailView> computeLivePayslips(PayrollPeriod period) {
        YearMonth ym = period.yearMonth();
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();

        List<PayrollDataAggregator.EmployeeRateRow> employees = aggregator.findEmployeesWithEffectiveRate(to);
        if (employees.isEmpty()) {
            return List.of();
        }

        Map<Long, BigDecimal> overrides = new HashMap<>();
        for (PayrollPeriodEmployee pe : periodEmployeeRepository.findByIdPeriodId(period.getId())) {
            if (pe.getStandardWorkdaysOverride() != null) {
                overrides.put(pe.getId().getEmployeeId(), pe.getStandardWorkdaysOverride());
            }
        }

        Map<Long, PayrollDataAggregator.AttendanceAgg> attendanceMap = aggregator.aggregateConfirmedAttendance(from, to);
        Map<Long, List<com.repairbook.payroll.domain.strategy.PayStrategy.OvertimeSlice>> overtimeMap =
                aggregator.aggregatePaidOvertime(from, to);
        Map<Long, List<PayrollCalculator.ReimbursementInput>> expenseMap =
                aggregator.findApprovedReimbursements(period.getId(), from, to);
        Map<Long, List<PayrollCalculator.AdjustmentInput>> adjMap = adjustmentRepository
                .findByPeriodIdOrderByIdAsc(period.getId())
                .stream()
                .collect(Collectors.groupingBy(
                        PayrollAdjustment::getEmployeeId,
                        Collectors.mapping(
                                a -> new PayrollCalculator.AdjustmentInput(a.getId(), a.getType(), a.getAmount(), a.getReason()),
                                Collectors.toList()
                        )
                ));

        int standardMinutesPerDay = period.getStandardHours().multiply(BigDecimal.valueOf(60)).intValue();
        List<PayslipDetailView> result = new ArrayList<>();

        for (PayrollDataAggregator.EmployeeRateRow emp : employees) {
            BigDecimal override = overrides.get(emp.employeeId());
            BigDecimal effectiveWorkdays = override != null ? override : period.getStandardWorkdays();

            PayrollDataAggregator.AttendanceAgg att = attendanceMap.getOrDefault(
                    emp.employeeId(),
                    new PayrollDataAggregator.AttendanceAgg(0, 0)
            );
            // Quy tắc docs/01 mục 5.3: LEAVE_PAID & HOLIDAY tính 1 công cho MONTHLY, 0 công cho DAILY/HOURLY
            int regularMinutes = att.workRegularMinutes()
                    + (emp.payType() == PayType.MONTHLY ? att.paidLeaveOrHolidayDays() * standardMinutesPerDay : 0);

            var computed = calculator.compute(new PayrollCalculator.CalculationRequest(
                    emp.payType(),
                    emp.rateAmount(),
                    effectiveWorkdays,
                    period.getStandardHours(),
                    period.getExtraDayMultiplier(),
                    regularMinutes,
                    overtimeMap.getOrDefault(emp.employeeId(), List.of()),
                    adjMap.getOrDefault(emp.employeeId(), List.of()),
                    expenseMap.getOrDefault(emp.employeeId(), List.of())
            ));

            List<PayslipDetailView.LineView> lineViews = computed.lines().stream()
                    .map(l -> new PayslipDetailView.LineView(
                            null, l.lineType(), l.description(), l.quantity(), l.unitAmount(), l.amount(), l.refType(), l.refId()
                    ))
                    .toList();

            result.add(new PayslipDetailView(
                    null,
                    period.getId(),
                    period.getYear(),
                    period.getMonth(),
                    emp.employeeId(),
                    emp.employeeCode(),
                    emp.employeeName(),
                    computed.payType(),
                    computed.rateAmount(),
                    computed.standardWorkdays(),
                    override,
                    computed.regularMinutes(),
                    computed.paidOvertimeMinutes(),
                    computed.grossAmount(),
                    computed.deductionAmount(),
                    computed.netAmount(),
                    "PREVIEW",
                    lineViews
            ));
        }
        return result;
    }

    private List<PayslipDetailView> loadSnapshotPayslips(PayrollPeriod period) {
        List<Payslip> slips = payslipRepository.findByPeriodIdOrderByEmployeeIdAsc(period.getId());
        if (slips.isEmpty()) {
            return List.of();
        }
        Map<Long, String[]> briefs = aggregator.findEmployeeBriefsByIds(
                slips.stream().map(Payslip::getEmployeeId).toList()
        );
        Map<Long, List<PayslipLine>> linesByPayslip = payslipLineRepository.findByPayslipIdInOrderByIdAsc(
                slips.stream().map(Payslip::getId).toList()
        ).stream().collect(Collectors.groupingBy(PayslipLine::getPayslipId));

        List<PayslipDetailView> views = new ArrayList<>();
        for (Payslip slip : slips) {
            String[] brief = briefs.getOrDefault(slip.getEmployeeId(), new String[]{"", ""});
            views.add(toSnapshotView(
                    period,
                    slip,
                    brief[0],
                    brief[1],
                    linesByPayslip.getOrDefault(slip.getId(), List.of())
            ));
        }
        return views;
    }

    private PayslipDetailView toSnapshotView(
            PayrollPeriod period,
            Payslip slip,
            String empCode,
            String empName,
            List<PayslipLine> lines
    ) {
        List<PayslipDetailView.LineView> lineViews = lines.stream()
                .map(l -> new PayslipDetailView.LineView(
                        l.getId(), l.getLineType(), l.getDescription(), l.getQuantity(), l.getUnitAmount(), l.getAmount(), l.getRefType(), l.getRefId()
                ))
                .toList();
        return new PayslipDetailView(
                slip.getId(),
                period.getId(),
                period.getYear(),
                period.getMonth(),
                slip.getEmployeeId(),
                empCode,
                empName,
                slip.getPayType(),
                slip.getRateAmount(),
                slip.getStandardWorkdays(),
                null,
                slip.getRegularMinutes(),
                slip.getPaidOvertimeMinutes(),
                slip.getGrossAmount(),
                slip.getDeductionAmount(),
                slip.getNetAmount(),
                slip.getStatus(),
                lineViews
        );
    }

    private PayrollPeriod findPeriodOrThrow(Long id) {
        return periodRepository.findById(id)
                .orElseThrow(() -> new BusinessException("PAYROLL_PERIOD_NOT_FOUND", "Không tìm thấy kỳ lương #" + id + ".", HttpStatus.NOT_FOUND));
    }

    private void requirePeriodOpen(PayrollPeriod period) {
        if (period.getStatus() != PayrollPeriodStatus.OPEN) {
            throw new BusinessException(
                    "PAYROLL_PERIOD_LOCKED",
                    "Kỳ lương tháng " + period.getMonth() + "/" + period.getYear() + " đã chốt nên không thể chỉnh sửa.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }
    }

    private void requireOwner(CurrentUser currentUser) {
        if (!currentUser.isOwner()) {
            throw new BusinessException("ACCESS_DENIED", "Chỉ chủ cửa hàng mới được thực hiện thao tác này.", HttpStatus.FORBIDDEN);
        }
    }

    private void requireManagerOrOwner(CurrentUser currentUser) {
        if (!currentUser.isManagerOrOwner()) {
            throw new BusinessException("ACCESS_DENIED", "Chỉ chủ cửa hàng hoặc quản lý mới được truy cập bảng lương.", HttpStatus.FORBIDDEN);
        }
    }

    private Long requireOwnEmployeeId(CurrentUser currentUser) {
        if (currentUser.employeeId() == null) {
            throw new BusinessException("EMPLOYEE_PROFILE_REQUIRED", "Tài khoản chưa gắn hồ sơ nhân viên.", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        return currentUser.employeeId();
    }

    private Map<String, Object> periodSnapshot(PayrollPeriod p) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("year", p.getYear());
        map.put("month", p.getMonth());
        map.put("status", p.getStatus().name());
        map.put("standardWorkdays", p.getStandardWorkdays().toPlainString());
        return map;
    }

    private String csv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
