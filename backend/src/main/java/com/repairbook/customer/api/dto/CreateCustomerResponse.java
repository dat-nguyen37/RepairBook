package com.repairbook.customer.api.dto;

import java.util.List;

public record CreateCustomerResponse(
        CustomerResponse customer,
        boolean duplicatePhoneWarning,
        String warningMessage,
        List<DuplicateCustomerBrief> duplicateCustomers
) {
    public record DuplicateCustomerBrief(Long id, String name, String phone) {}
}
