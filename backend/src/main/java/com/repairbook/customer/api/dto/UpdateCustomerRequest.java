package com.repairbook.customer.api.dto;

import com.repairbook.customer.domain.CustomerStatus;
import jakarta.validation.constraints.Size;

public record UpdateCustomerRequest(
        @Size(min = 1, max = 150, message = "Tên khách hàng phải từ 1 đến 150 ký tự")
        String name,

        @Size(max = 30, message = "Số điện thoại tối đa 30 ký tự")
        String phone,

        @Size(max = 500, message = "Địa chỉ tối đa 500 ký tự")
        String address,

        @Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự")
        String note,

        CustomerStatus status
) {
}
