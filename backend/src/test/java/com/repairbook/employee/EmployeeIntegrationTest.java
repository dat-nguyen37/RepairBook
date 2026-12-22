package com.repairbook.employee;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repairbook.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EmployeeIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void employeeCanOnlyViewOwnProfileAndOwnerManagesPayRatesWithAudit() throws Exception {
        String ownerToken = login("owner", "Owner@123456");

        // 1. Chủ tạo 2 nhân viên
        long emp1Id = createEmployee(ownerToken, "NV001", "Nguyễn Văn Thợ", "0901234567", "OFFICIAL");
        long emp2Id = createEmployee(ownerToken, "NV002", "Trần Thời Vụ", "0909888777", "SEASONAL");

        // 2. Tạo tài khoản cho nhân viên 1 và một tài khoản quản lý
        createUser(ownerToken, "tho_mot", "Pass@12345", "EMPLOYEE", emp1Id);
        createUser(ownerToken, "quan_ly", "Pass@12345", "MANAGER", null);

        String emp1Token = login("tho_mot", "Pass@12345");
        String managerToken = login("quan_ly", "Pass@12345");

        // 3. Nhân viên chỉ xem được hồ sơ của chính mình, xem người khác bị 403
        mockMvc.perform(get("/api/v1/employees/" + emp1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("NV001"));

        mockMvc.perform(get("/api/v1/employees/" + emp2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Nhân viên không được gọi danh sách tất cả nhân viên
        mockMvc.perform(get("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isForbidden());

        // 4. Quản lý xem được danh sách (tìm trigram theo tên) nhưng không được thêm mức lương
        mockMvc.perform(get("/api/v1/employees")
                        .param("q", "Thời Vụ")
                        .param("page", "0")
                        .param("size", "20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].code").value("NV002"))
                .andExpect(jsonPath("$.totalItems").value(1));

        mockMvc.perform(post("/api/v1/employees/" + emp1Id + "/pay-rates")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "payType", "MONTHLY",
                                "amount", 10400000,
                                "effectiveFrom", "2026-01-01"
                        ))))
                .andExpect(status().isForbidden());

        // 5. Chủ thêm mức lương 1 (2026-01-01) rồi thêm mức lương 2 (2026-06-01) -> mức 1 tự đóng 2026-05-31
        mockMvc.perform(post("/api/v1/employees/" + emp1Id + "/pay-rates")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "payType", "MONTHLY",
                                "amount", 10400000,
                                "effectiveFrom", "2026-01-01"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(10400000));

        mockMvc.perform(post("/api/v1/employees/" + emp1Id + "/pay-rates")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "payType", "MONTHLY",
                                "amount", 11500000,
                                "effectiveFrom", "2026-06-01"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(11500000));

        // Chồng khoảng hiệu lực (trước hoặc bằng 2026-06-01) bị chặn 409
        mockMvc.perform(post("/api/v1/employees/" + emp1Id + "/pay-rates")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "payType", "MONTHLY",
                                "amount", 12000000,
                                "effectiveFrom", "2026-06-01"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAY_RATE_OVERLAP"));

        // Xác minh lịch sử mức lương: mức mới nhất mở, mức cũ đã đóng ngày 2026-05-31
        mockMvc.perform(get("/api/v1/employees/" + emp1Id + "/pay-rates")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].effectiveFrom").value("2026-06-01"))
                .andExpect(jsonPath("$[0].effectiveTo").doesNotExist())
                .andExpect(jsonPath("$[1].effectiveFrom").value("2026-01-01"))
                .andExpect(jsonPath("$[1].effectiveTo").value("2026-05-31"));

        // Kiểm tra audit_logs đã ghi nhận
        Integer auditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE entity_type = 'EMPLOYEE' AND entity_id = ?",
                Integer.class,
                emp1Id
        );
        assertThat(auditCount).isGreaterThanOrEqualTo(3);
    }

    private long createEmployee(String token, String code, String fullName, String phone, String type) throws Exception {
        String res = mockMvc.perform(post("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", code,
                                "fullName", fullName,
                                "phone", phone,
                                "position", "Thợ sửa chữa",
                                "employmentType", type,
                                "hiredOn", "2026-01-01"
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    private void createUser(String token, String username, String password, String role, Long employeeId) throws Exception {
        var payload = new java.util.HashMap<String, Object>();
        payload.put("username", username);
        payload.put("password", password);
        payload.put("role", role);
        if (employeeId != null) {
            payload.put("employeeId", employeeId);
        }
        mockMvc.perform(post("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated());
    }

    private String login(String username, String password) throws Exception {
        String res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", password
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("accessToken").asText();
    }
}

