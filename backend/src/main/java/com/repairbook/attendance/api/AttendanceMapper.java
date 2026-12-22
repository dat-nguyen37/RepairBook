package com.repairbook.attendance.api;

import com.repairbook.attendance.api.dto.AttendanceResponse;
import com.repairbook.attendance.api.dto.OvertimeResponse;
import com.repairbook.attendance.application.AttendanceView;
import com.repairbook.attendance.application.OvertimeView;
import com.repairbook.attendance.domain.AttendanceRecord;
import com.repairbook.attendance.domain.OvertimeEntry;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface AttendanceMapper {

    AttendanceResponse toResponse(AttendanceView view);

    @Mapping(target = "employeeCode", ignore = true)
    @Mapping(target = "employeeName", ignore = true)
    AttendanceResponse toResponse(AttendanceRecord record);

    OvertimeResponse toOvertimeResponse(OvertimeView view);

    @Mapping(target = "employeeCode", ignore = true)
    @Mapping(target = "employeeName", ignore = true)
    OvertimeResponse toOvertimeResponse(OvertimeEntry entry);
}
