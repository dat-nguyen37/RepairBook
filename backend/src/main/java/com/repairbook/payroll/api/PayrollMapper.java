package com.repairbook.payroll.api;

import com.repairbook.payroll.api.dto.PayrollDtos;
import com.repairbook.payroll.application.PayslipDetailView;
import com.repairbook.payroll.domain.PayrollAdjustment;
import com.repairbook.payroll.domain.PayrollPeriod;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface PayrollMapper {

    PayrollDtos.PeriodResponse toPeriodResponse(PayrollPeriod period);

    PayrollDtos.AdjustmentResponse toAdjustmentResponse(PayrollAdjustment adjustment);

    PayrollDtos.PayslipResponse toPayslipResponse(PayslipDetailView view);

    PayrollDtos.PayslipLineResponse toLineResponse(PayslipDetailView.LineView view);
}
