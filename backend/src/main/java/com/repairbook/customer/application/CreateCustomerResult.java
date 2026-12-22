package com.repairbook.customer.application;

import com.repairbook.customer.domain.Customer;

import java.util.List;

public record CreateCustomerResult(
        Customer customer,
        boolean duplicatePhoneWarning,
        List<Customer> duplicatePhoneCustomers
) {
}
