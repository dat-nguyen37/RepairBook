package com.repairbook.employee.application;

import com.repairbook.audit.application.AuditService;
import com.repairbook.common.error.BusinessException;
import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.paging.SortWhitelist;
import com.repairbook.common.security.CurrentUser;
import com.repairbook.employee.domain.Employee;
import com.repairbook.employee.domain.EmployeeStatus;
import com.repairbook.employee.domain.EmploymentType;
import com.repairbook.employee.domain.PayRate;
import com.repairbook.employee.domain.PayType;
import com.repairbook.employee.infrastructure.EmployeeRepository;
import com.repairbook.employee.infrastructure.PayRateRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class EmployeeService {

    private static final SortWhitelist SORT_WHITELIST = SortWhitelist.ofMap(
            Map.of(
                    "createdAt", "created_at",
                    "fullName", "full_name",
                    "code", "code"
            ),
            Sort.by(Sort.Direction.DESC, "created_at")
    );

    private final EmployeeRepository employeeRepository;
    private final PayRateRepository payRateRepository;
    private final AuditService auditService;

    public EmployeeService(
            EmployeeRepository employeeRepository,
            PayRateRepository payRateRepository,
            AuditService auditService
    ) {
        this.employeeRepository = employeeRepository;
        this.payRateRepository = payRateRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<EmployeeSummaryView> list(
            EmployeeStatus status,
            EmploymentType employmentType,
            String q,
            PageRequestParams pageParams,
            CurrentUser currentUser
    ) {
        if (!currentUser.isManagerOrOwner()) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Bạn không có quyền xem danh sách nhân viên.",
                    HttpStatus.FORBIDDEN
            );
        }

        Pageable pageable = pageParams.toPageable(SORT_WHITELIST);
        String trimmedQuery = q == null ? null : q.trim();
        Page<EmployeeSummaryView> page = employeeRepository.searchSummaries(
                status == null ? null : status.name(),
                employmentType == null ? null : employmentType.name(),
                trimmedQuery,
                pageable
        ).map(p -> new EmployeeSummaryView(
                p.getId(),
                p.getCode(),
                p.getFullName(),
                p.getPhone(),
                p.getPosition(),
                p.getEmploymentType(),
                p.getStatus(),
                p.getHiredOn(),
                p.getCreatedAt()
        ));

        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public Employee getById(Long id, CurrentUser currentUser) {
        if (!currentUser.isManagerOrOwner()) {
            if (currentUser.employeeId() == null || !currentUser.employeeId().equals(id)) {
                throw new BusinessException(
                        "ACCESS_DENIED",
                        "Bạn chỉ được xem hồ sơ của chính mình.",
                        HttpStatus.FORBIDDEN
                );
            }
        }
        return findEmployeeOrThrow(id);
    }

    @Transactional(readOnly = true)
    public boolean existsById(Long id) {
        return employeeRepository.existsById(id);
    }

    @Transactional(readOnly = true)
    public Map<Long, String> findNamesByIds(java.util.Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> result = new LinkedHashMap<>();
        employeeRepository.findAllById(ids).forEach(e -> result.put(e.getId(), e.getFullName()));
        return result;
    }

    @Transactional
    public Employee create(
            String code,
            String fullName,
            String phone,
            String position,
            EmploymentType employmentType,
            LocalDate hiredOn,
            String note,
            CurrentUser currentUser
    ) {
        requireOwner(currentUser);
        String normalizedCode = code.trim().toUpperCase();
        if (employeeRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new BusinessException(
                    "EMPLOYEE_CODE_DUPLICATE",
                    "Mã nhân viên '" + normalizedCode + "' đã tồn tại.",
                    HttpStatus.CONFLICT
            );
        }

        Employee saved = employeeRepository.save(new Employee(
                normalizedCode,
                fullName.trim(),
                trimToNull(phone),
                trimToNull(position),
                employmentType,
                hiredOn,
                trimToNull(note),
                currentUser.userId()
        ));

        auditService.record(
                currentUser.userId(),
                "EMPLOYEE_CREATED",
                "EMPLOYEE",
                saved.getId(),
                null,
                employeeSnapshot(saved),
                null
        );
        return saved;
    }

    @Transactional
    public Employee update(
            Long id,
            String fullName,
            String phone,
            String position,
            EmploymentType employmentType,
            EmployeeStatus status,
            LocalDate hiredOn,
            LocalDate leftOn,
            String note,
            CurrentUser currentUser
    ) {
        requireOwner(currentUser);
        Employee employee = findEmployeeOrThrow(id);
        Map<String, Object> before = employeeSnapshot(employee);

        LocalDate resolvedHiredOn = hiredOn != null ? hiredOn : employee.getHiredOn();
        if (leftOn != null && resolvedHiredOn != null && leftOn.isBefore(resolvedHiredOn)) {
            throw new BusinessException(
                    "INVALID_EMPLOYMENT_DATES",
                    "Ngày nghỉ việc không được trước ngày vào làm.",
                    HttpStatus.BAD_REQUEST
            );
        }

        employee.updateProfile(
                fullName != null ? fullName.trim() : null,
                phone != null ? trimToNull(phone) : null,
                position != null ? trimToNull(position) : null,
                employmentType,
                status,
                hiredOn,
                leftOn,
                note != null ? trimToNull(note) : null,
                currentUser.userId()
        );

        Employee saved = employeeRepository.save(employee);
        auditService.record(
                currentUser.userId(),
                "EMPLOYEE_UPDATED",
                "EMPLOYEE",
                saved.getId(),
                before,
                employeeSnapshot(saved),
                null
        );
        return saved;
    }

    @Transactional(readOnly = true)
    public List<PayRate> listPayRates(Long employeeId, CurrentUser currentUser) {
        requireOwner(currentUser);
        findEmployeeOrThrow(employeeId);
        return payRateRepository.findByEmployeeIdOrderByEffectiveFromDesc(employeeId);
    }

    @Transactional
    public PayRate addPayRate(
            Long employeeId,
            PayType payType,
            long amount,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            CurrentUser currentUser
    ) {
        requireOwner(currentUser);
        findEmployeeOrThrow(employeeId);

        if (amount <= 0) {
            throw new BusinessException(
                    "INVALID_PAY_RATE_AMOUNT",
                    "Mức lương phải lớn hơn 0 đồng.",
                    HttpStatus.BAD_REQUEST
            );
        }
        if (effectiveTo != null && effectiveTo.isBefore(effectiveFrom)) {
            throw new BusinessException(
                    "INVALID_PAY_RATE_DATES",
                    "Ngày kết thúc hiệu lực phải lớn hơn hoặc bằng ngày bắt đầu.",
                    HttpStatus.BAD_REQUEST
            );
        }

        Map<String, Object> before = null;
        var openRateOpt = payRateRepository.findFirstByEmployeeIdAndEffectiveToIsNullOrderByEffectiveFromDesc(employeeId);
        if (openRateOpt.isPresent()) {
            PayRate openRate = openRateOpt.get();
            if (!effectiveFrom.isAfter(openRate.getEffectiveFrom())) {
                throw new BusinessException(
                        "PAY_RATE_OVERLAP",
                        "Ngày bắt đầu mức lương mới phải sau ngày bắt đầu của mức lương hiện tại (" + openRate.getEffectiveFrom() + ").",
                        HttpStatus.CONFLICT
                );
            }
            before = payRateSnapshot(openRate);
            openRate.closeOn(effectiveFrom.minusDays(1));
            payRateRepository.saveAndFlush(openRate);
        }

        PayRate saved = payRateRepository.saveAndFlush(new PayRate(
                employeeId,
                payType,
                amount,
                effectiveFrom,
                effectiveTo,
                currentUser.userId()
        ));

        auditService.record(
                currentUser.userId(),
                "PAY_RATE_ADDED",
                "EMPLOYEE",
                employeeId,
                before,
                payRateSnapshot(saved),
                null
        );
        return saved;
    }

    private Employee findEmployeeOrThrow(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "EMPLOYEE_NOT_FOUND",
                        "Không tìm thấy nhân viên có mã #" + id + ".",
                        HttpStatus.NOT_FOUND
                ));
    }

    private void requireOwner(CurrentUser currentUser) {
        if (!currentUser.isOwner()) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Chỉ chủ cửa hàng mới được thực hiện thao tác này.",
                    HttpStatus.FORBIDDEN
            );
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private Map<String, Object> employeeSnapshot(Employee e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("code", e.getCode());
        map.put("fullName", e.getFullName());
        map.put("phone", e.getPhone());
        map.put("position", e.getPosition());
        map.put("employmentType", e.getEmploymentType().name());
        map.put("status", e.getStatus().name());
        map.put("hiredOn", e.getHiredOn() != null ? e.getHiredOn().toString() : null);
        map.put("leftOn", e.getLeftOn() != null ? e.getLeftOn().toString() : null);
        return map;
    }

    private Map<String, Object> payRateSnapshot(PayRate r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", r.getId());
        map.put("payType", r.getPayType().name());
        map.put("amount", r.getAmount());
        map.put("effectiveFrom", r.getEffectiveFrom().toString());
        map.put("effectiveTo", r.getEffectiveTo() != null ? r.getEffectiveTo().toString() : null);
        return map;
    }
}

