package com.repairbook.customer.api;

import com.repairbook.customer.api.dto.CustomerResponse;
import com.repairbook.customer.application.CustomerSummaryView;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface CustomerMapper {

    CustomerResponse toResponse(CustomerSummaryView view);
}
