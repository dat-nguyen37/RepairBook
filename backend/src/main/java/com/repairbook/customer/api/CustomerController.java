package com.repairbook.customer.api;

import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.security.SecurityContextHelper;
import com.repairbook.customer.api.dto.CreateCustomerRequest;
import com.repairbook.customer.api.dto.CreateCustomerResponse;
import com.repairbook.customer.api.dto.CustomerResponse;
import com.repairbook.customer.api.dto.UpdateCustomerRequest;
import com.repairbook.customer.application.CustomerService;
import com.repairbook.customer.domain.CustomerStatus;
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

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService customerService;
    private final CustomerMapper customerMapper;

    public CustomerController(CustomerService customerService, CustomerMapper customerMapper) {
        this.customerService = customerService;
        this.customerMapper = customerMapper;
    }

    @GetMapping
    public PageResponse<CustomerResponse> list(
            @RequestParam(required = false) CustomerStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var params = new PageRequestParams(page, size, sort, true);
        var result = customerService.list(status, q, params, currentUser);
        return new PageResponse<>(
                result.items().stream().map(customerMapper::toResponse).toList(),
                result.page(),
                result.size(),
                result.totalItems(),
                result.totalPages()
        );
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreateCustomerResponse create(@Valid @RequestBody CreateCustomerRequest request) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var result = customerService.create(
                request.name(),
                request.phone(),
                request.address(),
                request.note(),
                currentUser
        );
        var c = result.customer();
        var response = new CustomerResponse(
                c.getId(), c.getName(), c.getPhone(), c.getAddress(), c.getNote(),
                c.getStatus(), 0L, 0L, 0L, c.getCreatedAt(), c.getUpdatedAt()
        );
        var duplicates = result.duplicatePhoneCustomers().stream()
                .map(d -> new CreateCustomerResponse.DuplicateCustomerBrief(d.getId(), d.getName(), d.getPhone()))
                .toList();
        String warning = result.duplicatePhoneWarning()
                ? "Cảnh báo: Số điện thoại này đã tồn tại ở " + duplicates.size() + " khách hàng khác."
                : null;
        return new CreateCustomerResponse(response, result.duplicatePhoneWarning(), warning, duplicates);
    }

    @GetMapping("/{id}")
    public CustomerResponse getById(@PathVariable Long id) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return customerMapper.toResponse(customerService.getById(id, currentUser));
    }

    @PatchMapping("/{id}")
    public CustomerResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCustomerRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return customerMapper.toResponse(customerService.update(
                id,
                request.name(),
                request.phone(),
                request.address(),
                request.note(),
                request.status(),
                currentUser
        ));
    }
}
