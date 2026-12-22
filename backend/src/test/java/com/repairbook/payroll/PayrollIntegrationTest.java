package com.repairbook.payroll;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.repairbook.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PayrollIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullPayrollLifecyclePendingOtGuardIdempotentLockUnlockPayPdfAndPermissions() throws Exception {
        String ownerToken = login("owner", "Owner@123456");

        // 1. Tạo nhân viên DAILY 300.000đ/ngày và tài khoản
        long empId = createEmployee(ownerToken, "NV_BL1", "Trần Minh Lương", "0909888777");
        addPayRate(ownerToken, empId, "DAILY", 300_000L, "2026-01-01");
        createUser(ownerToken, "tho_bl1", "Pass@12345", "EMPLOYEE", empId);
        String empToken = login("tho_bl1", "Pass@12345");

        // 2. Chấm công tháng 2026-10: 1 ngày làm 10h (8h regular + 2h OT PENDING)
        mockMvc.perform(put("/api/v1/attendance/" + empId + "/2026-10-05")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "dayType", "WORK",
                                "checkInAt", "2026-10-05T01:00:00Z",
                                "checkOutAt", "2026-10-05T11:00:00Z",
                                "breakMinutes", 0
                        ))))
                .andExpect(status().isOk());

        // 3. Tạo khoản hoàn ứng 180.000đ (quản lý tạo hộ + duyệt ngay, ngày chi 2026-10-06)
        // Lưu ý: tạo trước khi mở kỳ 2026-10 để kiểm tra gom vào kỳ 2026-10
        mockMvc.perform(multipart("/api/v1/expense-claims")
                        .param("employeeId", String.valueOf(empId))
                        .param("description", "Mua vật tư lắp đặt")
                        .param("amount", "180000")
                        .param("spentOn", "2026-10-06")
                        .param("autoApprove", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isCreated());

        // 4. Mở kỳ lương tháng 10/2026 với công chuẩn 27
        String periodJson = mockMvc.perform(post("/api/v1/payroll/periods")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "year", 2026,
                                "month", 10,
                                "standardWorkdays", 27
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn().getResponse().getContentAsString();
        long periodId = objectMapper.readTree(periodJson).get("id").asLong();

        // Thêm thưởng 100.000đ và ứng lương 50.000đ
        String adj1Json = mockMvc.perform(post("/api/v1/payroll/periods/" + periodId + "/adjustments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "employeeId", empId,
                                "type", "BONUS",
                                "amount", 100_000,
                                "reason", "Thưởng hoàn thành tốt"
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long adj1Id = objectMapper.readTree(adj1Json).get("id").asLong();

        mockMvc.perform(post("/api/v1/payroll/periods/" + periodId + "/adjustments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "employeeId", empId,
                                "type", "ADVANCE",
                                "amount", 50_000,
                                "reason", "Ứng lương"
                        ))))
                .andExpect(status().isCreated());

        // 5. Chốt lương khi còn giờ làm thêm PENDING -> phải bị chặn 422 PENDING_OVERTIME_EXISTS
        mockMvc.perform(post("/api/v1/payroll/periods/" + periodId + "/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PENDING_OVERTIME_EXISTS"));

        // Nhân viên chưa được xem phiếu lương khi kỳ còn OPEN -> 403
        mockMvc.perform(get("/api/v1/payroll/periods/" + periodId + "/payslips/" + empId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + empToken))
                .andExpect(status().isForbidden());

        // 6. Duyệt giờ làm thêm tháng 10 với hệ số 1.5 -> 2h * 37.500 * 1.5 = 112.500đ
        String otJson = mockMvc.perform(get("/api/v1/overtime")
                        .param("decision", "PENDING")
                        .param("from", "2026-10-01")
                        .param("to", "2026-10-31")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long otId = objectMapper.readTree(otJson).get("items").get(0).get("id").asLong();

        mockMvc.perform(post("/api/v1/overtime/" + otId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decision", "PAID", "multiplier", 1.5))))
                .andExpect(status().isOk());

        // 7. Chốt lương thành công -> BASE 300.000 + OT 112.500 + BONUS 100.000 - ADVANCE 50.000 = 462.500đ (nếu hoàn ứng gắn kỳ tháng 12)
        String lockJson = mockMvc.perform(post("/api/v1/payroll/periods/" + periodId + "/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period.status").value("LOCKED"))
                .andReturn().getResponse().getContentAsString();
        JsonNode lockedSlip = findEmployeeSlip(objectMapper.readTree(lockJson).get("payslips"), empId);
        assertThat(lockedSlip).isNotNull();
        assertThat(lockedSlip.get("netAmount").asLong()).isEqualTo(462_500L);

        // Chốt lần 2 -> idempotent, không tạo trùng, vẫn trả 200 LOCKED
        mockMvc.perform(post("/api/v1/payroll/periods/" + periodId + "/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period.status").value("LOCKED"));

        // Xóa điều chỉnh khi kỳ đã chốt -> bị chặn 422
        mockMvc.perform(delete("/api/v1/payroll/adjustments/" + adj1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAYROLL_PERIOD_LOCKED"));

        // 8. Nhân viên xem được phiếu lương của mình sau khi chốt + tải được PDF
        mockMvc.perform(get("/api/v1/payroll/me/payslips")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + empToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].netAmount").value(462_500));

        byte[] pdfBytes = mockMvc.perform(get("/api/v1/payroll/periods/" + periodId + "/payslips/" + empId + "/pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + empToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdfBytes, 0, 4)).isEqualTo("%PDF");

        // Xuất CSV bảng lương
        mockMvc.perform(get("/api/v1/payroll/periods/" + periodId + "/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk());

        // 9. Mở khóa kỳ lương (thiếu lý do -> 400; đủ lý do -> OPEN), rồi chốt lại và đánh dấu PAID
        mockMvc.perform(post("/api/v1/payroll/periods/" + periodId + "/unlock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "   "))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/payroll/periods/" + periodId + "/unlock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Điều chỉnh lại thưởng"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));

        mockMvc.perform(post("/api/v1/payroll/periods/" + periodId + "/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/payroll/periods/" + periodId + "/pay")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
    }

    private JsonNode findEmployeeSlip(JsonNode payslips, long empId) {
        for (JsonNode n : payslips) {
            if (n.get("employeeId").asLong() == empId) {
                return n;
            }
        }
        return null;
    }

    private String login(String username, String password) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username, "password", password))))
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
                                "employmentType", "SEASONAL"
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private void addPayRate(String token, long empId, String payType, long amount, String effectiveFrom) throws Exception {
        mockMvc.perform(post("/api/v1/employees/" + empId + "/pay-rates")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "payType", payType,
                                "amount", amount,
                                "effectiveFrom", effectiveFrom
                        ))))
                .andExpect(status().isCreated());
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
