package com.repairbook.customer.infrastructure;

import com.repairbook.customer.domain.CustomerStatus;

import java.time.Instant;

public interface CustomerSummaryProjection {
    Long getId();
    String getName();
    String getPhone();
    String getAddress();
    String getNote();
    CustomerStatus getStatus();
    long getTicketCount();
    long getTotalPaid();
    long getTotalDebt();
    Instant getCreatedAt();
    Instant getUpdatedAt();
}
