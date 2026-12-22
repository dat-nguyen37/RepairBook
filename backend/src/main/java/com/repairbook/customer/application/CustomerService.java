package com.repairbook.customer.application;

import com.repairbook.common.error.BusinessException;
import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.paging.SortWhitelist;
import com.repairbook.common.security.CurrentUser;
import com.repairbook.customer.domain.Customer;
import com.repairbook.customer.domain.CustomerStatus;
import com.repairbook.customer.infrastructure.CustomerRepository;
import com.repairbook.customer.infrastructure.CustomerSummaryProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class CustomerService {

    private static final SortWhitelist SORT_WHITELIST = SortWhitelist.ofMap(
            Map.of(
                    "createdAt", "created_at",
                    "name", "name"
            ),
            Sort.by(Sort.Direction.DESC, "created_at")
    );

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerSummaryView> list(
            CustomerStatus status,
            String q,
            PageRequestParams pageParams,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        Pageable pageable = pageParams.toPageable(SORT_WHITELIST);
        String trimmedQ = q == null ? null : q.trim();
        Page<CustomerSummaryView> page = customerRepository.searchSummaries(
                status == null ? null : status.name(),
                trimmedQ,
                pageable
        ).map(this::toView);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public CustomerSummaryView getById(Long id, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        return customerRepository.findDetailSummaryById(id)
                .map(this::toView)
                .orElseThrow(() -> notFound(id));
    }

    @Transactional(readOnly = true)
    public Customer getBasicEntity(Long id) {
        return customerRepository.findById(id).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public CreateCustomerResult create(
            String name,
            String phone,
            String address,
            String note,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        String normalizedPhone = trimToNull(phone);
        List<Customer> duplicates = normalizedPhone == null
                ? List.of()
                : customerRepository.findByPhone(normalizedPhone);

        Customer saved = customerRepository.save(new Customer(
                name.trim(),
                normalizedPhone,
                trimToNull(address),
                trimToNull(note),
                currentUser.userId()
        ));
        return new CreateCustomerResult(saved, !duplicates.isEmpty(), duplicates);
    }

    @Transactional
    public CustomerSummaryView update(
            Long id,
            String name,
            String phone,
            String address,
            String note,
            CustomerStatus status,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        Customer customer = customerRepository.findById(id).orElseThrow(() -> notFound(id));
        customer.update(
                name != null ? name.trim() : null,
                phone != null ? trimToNull(phone) : null,
                address != null ? trimToNull(address) : null,
                note != null ? trimToNull(note) : null,
                status,
                currentUser.userId()
        );
        customerRepository.saveAndFlush(customer);
        return getById(id, currentUser);
    }

    private void requireManagerOrOwner(CurrentUser currentUser) {
        if (!currentUser.isManagerOrOwner()) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Bạn không có quyền truy cập danh sách khách hàng.",
                    HttpStatus.FORBIDDEN
            );
        }
    }

    private BusinessException notFound(Long id) {
        return new BusinessException(
                "CUSTOMER_NOT_FOUND",
                "Không tìm thấy khách hàng có mã #" + id + ".",
                HttpStatus.NOT_FOUND
        );
    }

    private CustomerSummaryView toView(CustomerSummaryProjection p) {
        return new CustomerSummaryView(
                p.getId(),
                p.getName(),
                p.getPhone(),
                p.getAddress(),
                p.getNote(),
                p.getStatus(),
                p.getTicketCount(),
                p.getTotalPaid(),
                p.getTotalDebt(),
                p.getCreatedAt(),
                p.getUpdatedAt()
        );
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
