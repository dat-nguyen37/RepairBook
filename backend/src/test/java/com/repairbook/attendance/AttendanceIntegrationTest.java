package com.repairbook.attendance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.repairbook.AbstractIntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AttendanceIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void fullAttendanceAndOvertimeWorkflowPermissionsAndQueryCount() throws Exception {
        String ownerToken = login("owner", "Owner@123456");

        // 1. Tạo 2 nhân viên & tài khoản
        long emp1Id = createEmployee(ownerToken, "NV_CC1", "Nguyễn Văn Thợ 1", "0901112233");
        long emp2Id = createEmployee(ownerToken, "NV_CC2", "Trần Văn Thợ 2", "0904445566");
        createUser(ownerToken, "tho_cc1", "Pass@12345", "EMPLOYEE", emp1Id);
        createUser(ownerToken, "tho_cc2", "Pass@12345", "EMPLOYEE", emp2Id);
        String emp1Token = login("tho_cc1", "Pass@12345");
        String emp2Token = login("tho_cc2", "Pass@12345");

        // 2. Nhân viên 1 tự chấm công vào ca -> chấm lần 2 cùng ngày bị 409 -> ra ca thành công
        mockMvc.perform(post("/api/v1/attendance/check-in")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("note", "Đến xưởng đúng giờ"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("SELF"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(post("/api/v1/attendance/check-in")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ATTENDANCE_ALREADY_EXISTS"));

        mockMvc.perform(post("/api/v1/attendance/check-out")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("breakMinutes", 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkOutAt").isNotEmpty());

        // 3. Quản lý ghi hộ 6 giờ -> 360 phút regular (0.75 công), 0 overtime
        mockMvc.perform(put("/api/v1/attendance/" + emp1Id + "/2026-11-10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "dayType", "WORK",
                                "checkInAt", "2026-11-10T01:00:00Z",
                                "checkOutAt", "2026-11-10T07:00:00Z",
                                "breakMinutes", 0,
                                "note", "Làm 6 tiếng"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workedMinutes").value(360))
                .andExpect(jsonPath("$.regularMinutes").value(360))
                .andExpect(jsonPath("$.overtimeMinutes").value(0));

        // 4. Quản lý ghi hộ 10 giờ -> 480 phút regular + 120 phút overtime (sinh overtime_entry PENDING)
        String upsert10hJson = mockMvc.perform(put("/api/v1/attendance/" + emp1Id + "/2026-11-11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "dayType", "WORK",
                                "checkInAt", "2026-11-11T01:00:00Z",
                                "checkOutAt", "2026-11-11T11:00:00Z",
                                "breakMinutes", 0
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workedMinutes").value(600))
                .andExpect(jsonPath("$.regularMinutes").value(480))
                .andExpect(jsonPath("$.overtimeMinutes").value(120))
                .andReturn().getResponse().getContentAsString();
        long version0 = objectMapper.readTree(upsert10hJson).get("version").asLong();

        // 5. Quản lý sửa công thiếu lý do -> 400; sửa với version cũ -> 409; sửa đủ lý do -> 200
        mockMvc.perform(put("/api/v1/attendance/" + emp1Id + "/2026-11-11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "dayType", "WORK",
                                "checkInAt", "2026-11-11T01:00:00Z",
                                "checkOutAt", "2026-11-11T11:30:00Z",
                                "breakMinutes", 30,
                                "version", version0
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EDIT_REASON_REQUIRED"));

        mockMvc.perform(put("/api/v1/attendance/" + emp1Id + "/2026-11-11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "dayType", "WORK",
                                "checkInAt", "2026-11-11T01:00:00Z",
                                "checkOutAt", "2026-11-11T11:30:00Z",
                                "breakMinutes", 30,
                                "reason", "Bổ sung 30p nghỉ trưa",
                                "version", version0 + 99
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"));

        mockMvc.perform(put("/api/v1/attendance/" + emp1Id + "/2026-11-11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "dayType", "WORK",
                                "checkInAt", "2026-11-11T01:00:00Z",
                                "checkOutAt", "2026-11-11T11:30:00Z",
                                "breakMinutes", 30,
                                "reason", "Bổ sung 30p nghỉ trưa",
                                "version", version0
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workedMinutes").value(600))
                .andExpect(jsonPath("$.overtimeMinutes").value(120));

        // 6. Nhân viên sửa công người khác bị 403
        mockMvc.perform(put("/api/v1/attendance/" + emp2Id + "/2026-11-11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "dayType", "WORK",
                                "checkInAt", "2026-11-11T01:00:00Z",
                                "checkOutAt", "2026-11-11T09:00:00Z"
                        ))))
                .andExpect(status().isForbidden());

        // 7. Ghi công hàng loạt cho cả 2 nhân viên ngày 2026-11-12
        mockMvc.perform(post("/api/v1/attendance/bulk")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "workDate", "2026-11-12",
                                "employeeIds", List.of(emp1Id, emp2Id),
                                "dayType", "WORK",
                                "checkInAt", "2026-11-12T01:00:00Z",
                                "checkOutAt", "2026-11-12T09:00:00Z",
                                "breakMinutes", 0,
                                "note", "Chấm cả tổ"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // 8. Nhân viên 2 gửi 2 yêu cầu bổ sung công (1 cái duyệt, 1 cái từ chối)
        String req1Json = mockMvc.perform(post("/api/v1/attendance/requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "workDate", "2026-11-13",
                                "checkInAt", "2026-11-13T01:00:00Z",
                                "checkOutAt", "2026-11-13T10:30:00Z",
                                "breakMinutes", 30,
                                "reason", "Đi công trình quên bấm vào ca"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        long req1Id = objectMapper.readTree(req1Json).get("id").asLong();

        String req2Json = mockMvc.perform(post("/api/v1/attendance/requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "workDate", "2026-11-14",
                                "checkInAt", "2026-11-14T01:00:00Z",
                                "checkOutAt", "2026-11-14T09:00:00Z",
                                "breakMinutes", 0,
                                "reason", "Quên bấm"
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long req2Id = objectMapper.readTree(req2Json).get("id").asLong();

        // Nhân viên duyệt bị 403
        mockMvc.perform(post("/api/v1/attendance/" + req1Id + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isForbidden());

        // Chủ duyệt req1 -> CONFIRMED + sinh 60 phút overtime
        mockMvc.perform(post("/api/v1/attendance/" + req1Id + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("note", "Đã xác nhận với khách"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.overtimeMinutes").value(60));

        // Chủ từ chối req2 (thiếu lý do bị 400, đủ lý do -> REJECTED)
        mockMvc.perform(post("/api/v1/attendance/" + req2Id + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "  "))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/attendance/" + req2Id + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Ngày này nghỉ không làm"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        // 9. Kiểm tra danh sách giờ làm thêm + quyết định PAID/UNPAID + phân quyền xem OT
        String otListJson = mockMvc.perform(get("/api/v1/overtime")
                        .param("decision", "PENDING")
                        .param("from", "2026-11-01")
                        .param("to", "2026-11-30")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andReturn().getResponse().getContentAsString();
        JsonNode otItems = objectMapper.readTree(otListJson).get("items");
        long otId1 = otItems.get(0).get("id").asLong();
        long otId2 = otItems.get(1).get("id").asLong();

        // Nhân viên 1 chỉ thấy OT của chính mình
        mockMvc.perform(get("/api/v1/overtime")
                        .param("from", "2026-11-01")
                        .param("to", "2026-11-30")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].employeeId").value(emp1Id));

        // Nhân viên quyết định OT bị 403
        mockMvc.perform(post("/api/v1/overtime/" + otId1 + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decision", "PAID", "multiplier", 1.5))))
                .andExpect(status().isForbidden());

        // PAID thiếu multiplier bị 400
        mockMvc.perform(post("/api/v1/overtime/" + otId1 + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decision", "PAID"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OVERTIME_MULTIPLIER_REQUIRED"));

        // Chủ quyết định PAID 1.5 cho otId1 và UNPAID cho otId2
        mockMvc.perform(post("/api/v1/overtime/" + otId1 + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "PAID",
                                "multiplier", 1.5,
                                "note", "Tăng ca gấp cho khách"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("PAID"))
                .andExpect(jsonPath("$.multiplier").value(1.5));

        mockMvc.perform(post("/api/v1/overtime/" + otId2 + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "UNPAID",
                                "note", "Không tính tăng ca"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("UNPAID"));

        // 10. Kiểm tra GET /attendance/me của emp1 tháng 2026-11
        mockMvc.perform(get("/api/v1/attendance/me")
                        .param("month", "2026-11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        // 11. Kiểm tra số lượng SQL query của GET /attendance và GET /overtime (chống N+1)
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();

        mockMvc.perform(get("/api/v1/attendance")
                        .param("from", "2026-11-01")
                        .param("to", "2026-11-30")
                        .param("sort", "status,asc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(6));

        long attendanceQueries = stats.getPrepareStatementCount();
        assertThat(attendanceQueries).isLessThanOrEqualTo(3);

        stats.clear();
        mockMvc.perform(get("/api/v1/overtime")
                        .param("from", "2026-11-01")
                        .param("to", "2026-11-30")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2));

        long overtimeQueries = stats.getPrepareStatementCount();
        assertThat(overtimeQueries).isLessThanOrEqualTo(3);
    }

    private String login(String username, String password) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", password
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asText();
    }

    private long createEmployee(String token, String code, String fullName, String phone) throws Exception {
        String body = mockMvc.perform(post("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", code,
                                "fullName", fullName,
                                "phone", phone,
                                "employmentType", "OFFICIAL"
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private void createUser(String token, String username, String password, String role, Long employeeId) throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", password,
                                "role", role,
                                "employeeId", employeeId
                        ))))
                .andExpect(status().isCreated());
    }
}
