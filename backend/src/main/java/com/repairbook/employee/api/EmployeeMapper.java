package com.repairbook.employee.api;

import com.repairbook.employee.api.dto.EmployeeDetailResponse;
import com.repairbook.employee.api.dto.EmployeeSummaryResponse;
import com.repairbook.employee.api.dto.PayRateResponse;
import com.repairbook.employee.application.EmployeeSummaryView;
import com.repairbook.employee.domain.Employee;
import com.repairbook.employee.domain.PayRate;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface EmployeeMapper {

    EmployeeSummaryResponse toSummaryResponse(EmployeeSummaryView view);

    EmployeeDetailResponse toDetailResponse(Employee employee);

    PayRateResponse toPayRateResponse(PayRate payRate);
}

