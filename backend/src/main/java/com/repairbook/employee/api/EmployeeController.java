package com.repairbook.employee.api;

import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.security.SecurityContextHelper;
import com.repairbook.employee.api.dto.CreateEmployeeRequest;
import com.repairbook.employee.api.dto.CreatePayRateRequest;
import com.repairbook.employee.api.dto.EmployeeDetailResponse;
import com.repairbook.employee.api.dto.EmployeeSummaryResponse;
import com.repairbook.employee.api.dto.PayRateResponse;
import com.repairbook.employee.api.dto.UpdateEmployeeRequest;
import com.repairbook.employee.application.EmployeeService;
import com.repairbook.employee.domain.EmployeeStatus;
import com.repairbook.employee.domain.EmploymentType;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/employees")
public class EmployeeController {

    private final EmployeeService employeeService;
    private final EmployeeMapper employeeMapper;

    public EmployeeController(EmployeeService employeeService, EmployeeMapper employeeMapper) {
        this.employeeService = employeeService;
        this.employeeMapper = employeeMapper;
    }

    @GetMapping
    public PageResponse<EmployeeSummaryResponse> list(
            @RequestParam(required = false) EmployeeStatus status,
            @RequestParam(required = false) EmploymentType employmentType,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var params = new PageRequestParams(page, size, sort, true);
        var result = employeeService.list(status, employmentType, q, params, currentUser);
        return new PageResponse<>(
                result.items().stream().map(employeeMapper::toSummaryResponse).toList(),
                result.page(),
                result.size(),
                result.totalItems(),
                result.totalPages()
        );
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeDetailResponse create(@Valid @RequestBody CreateEmployeeRequest request) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var created = employeeService.create(
                request.code(),
                request.fullName(),
                request.phone(),
                request.position(),
                request.employmentType(),
                request.hiredOn(),
                request.note(),
                currentUser
        );
        return employeeMapper.toDetailResponse(created);
    }

    @GetMapping("/{id}")
    public EmployeeDetailResponse getById(@PathVariable Long id) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return employeeMapper.toDetailResponse(employeeService.getById(id, currentUser));
    }

    @PatchMapping("/{id}")
    public EmployeeDetailResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateEmployeeRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var updated = employeeService.update(
                id,
                request.fullName(),
                request.phone(),
                request.position(),
                request.employmentType(),
                request.status(),
                request.hiredOn(),
                request.leftOn(),
                request.note(),
                currentUser
        );
        return employeeMapper.toDetailResponse(updated);
    }

    @GetMapping("/{id}/pay-rates")
    public List<PayRateResponse> listPayRates(@PathVariable Long id) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return employeeService.listPayRates(id, currentUser).stream()
                .map(employeeMapper::toPayRateResponse)
                .toList();
    }

    @PostMapping("/{id}/pay-rates")
    @ResponseStatus(HttpStatus.CREATED)
    public PayRateResponse addPayRate(
            @PathVariable Long id,
            @Valid @RequestBody CreatePayRateRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var saved = employeeService.addPayRate(
                id,
                request.payType(),
                request.amount(),
                request.effectiveFrom(),
                request.effectiveTo(),
                currentUser
        );
        return employeeMapper.toPayRateResponse(saved);
    }
}

