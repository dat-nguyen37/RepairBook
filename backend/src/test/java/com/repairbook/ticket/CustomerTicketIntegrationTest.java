package com.repairbook.ticket;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerTicketIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void fullTicketWorkflowPermissionsOptimisticLockPdfAndNoNPlusOne() throws Exception {
        String ownerToken = login("owner", "Owner@123456");

        // 1. Tạo thợ & tài khoản thợ
        long techId = createEmployee(ownerToken, "THO_L2", "Lê Văn Kỹ Thuật", "0911222333");
        createUser(ownerToken, "tech_l2", "Pass@12345", "EMPLOYEE", techId);
        String techToken = login("tech_l2", "Pass@12345");

        // 2. Tạo khách hàng và kiểm tra cảnh báo trùng SĐT
        long customerId = createCustomer(ownerToken, "Anh Minh Điều Hòa", "0988111222", "12 Nguyễn Trãi", false);
        createCustomer(ownerToken, "Chị Hoa Cùng SĐT", "0988111222", "15 Nguyễn Trãi", true);

        // 3. Tạo 2 phiếu sửa chữa (phiếu 1 sẽ gán cho tech, phiếu 2 không gán)
        JsonNode ticket1 = createTicket(ownerToken, customerId, "Điều hòa", "Daikin", "Không mát");
        long ticket1Id = ticket1.get("id").asLong();
        long version0 = ticket1.get("version").asLong();
        JsonNode ticket2 = createTicket(ownerToken, customerId, "Tủ lạnh", "Samsung", "Chảy nước");
        long ticket2Id = ticket2.get("id").asLong();

        // 4. Kiểm tra chuyển trạng thái sai bị chặn 409 (NEW -> COMPLETED)
        mockMvc.perform(post("/api/v1/tickets/" + ticket1Id + "/transitions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("to", "COMPLETED"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));

        // 5. Gán thợ cho phiếu 1 -> tự chuyển NEW -> ASSIGNED
        mockMvc.perform(post("/api/v1/tickets/" + ticket1Id + "/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assignments", List.of(Map.of(
                                        "employeeId", techId,
                                        "role", "LEAD",
                                        "commissionShare", 100
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.assignments[0].employeeName").value("Lê Văn Kỹ Thuật"));

        // 6. Kiểm tra phân quyền thợ: chỉ thấy phiếu 1, xem phiếu 2 bị 403
        mockMvc.perform(get("/api/v1/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + techToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(ticket1Id));

        mockMvc.perform(get("/api/v1/tickets/" + ticket2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + techToken))
                .andExpect(status().isForbidden());

        // 7. Thợ chuyển phiếu 1 sang IN_PROGRESS và ghi vật tư (nhưng bị chặn nếu sửa tiền công)
        mockMvc.perform(post("/api/v1/tickets/" + ticket1Id + "/transitions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("to", "IN_PROGRESS", "note", "Bắt đầu kiểm tra"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(put("/api/v1/tickets/" + ticket1Id + "/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "items", List.of(Map.of(
                                        "itemType", "LABOR",
                                        "name", "Công sửa",
                                        "quantity", 1,
                                        "unitPrice", 200000
                                ))
                        ))))
                .andExpect(status().isForbidden());

        // 8. Chủ cập nhật dòng công + vật tư + giảm giá -> kiểm tra tổng tiền đúng
        // Công 300.000 + Ống đồng 2.5m * 100.000 = 250.000 - giảm 50.000 = 500.000đ
        mockMvc.perform(put("/api/v1/tickets/" + ticket1Id + "/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "discount", 50000,
                                "items", List.of(
                                        Map.of("itemType", "LABOR", "name", "Công vệ sinh & nạp gas", "quantity", 1, "unitPrice", 300000),
                                        Map.of("itemType", "PART", "name", "Ống đồng", "quantity", 2.5, "unitPrice", 100000)
                                )
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.laborTotal").value(300000))
                .andExpect(jsonPath("$.partsTotal").value(250000))
                .andExpect(jsonPath("$.discount").value(50000))
                .andExpect(jsonPath("$.totalAmount").value(500000))
                .andExpect(jsonPath("$.debtAmount").value(500000));

        // 9. Kiểm tra optimistic lock khi sửa phiếu bằng version cũ -> 409
        mockMvc.perform(patch("/api/v1/tickets/" + ticket1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "version", version0,
                                "deviceModel", "FTKB35"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"));

        // 10. Hoàn thành phiếu, thu tiền 2 lần, chặn thu quá số tiền
        mockMvc.perform(post("/api/v1/tickets/" + ticket1Id + "/transitions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("to", "COMPLETED", "note", "Đã chạy mát"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        String payRes = mockMvc.perform(post("/api/v1/tickets/" + ticket1Id + "/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("amount", 300000, "method", "CASH", "note", "Thu đợt 1"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paidAmount").value(300000))
                .andExpect(jsonPath("$.debtAmount").value(200000))
                .andReturn().getResponse().getContentAsString();
        long paymentId = objectMapper.readTree(payRes).get("payments").get(0).get("id").asLong();

        // Thu vượt số còn lại (250.000 > 200.000) -> 422
        mockMvc.perform(post("/api/v1/tickets/" + ticket1Id + "/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("amount", 250000, "method", "TRANSFER"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_DEBT"));

        // Hủy khoản thu có lý do -> paidAmount về 0
        mockMvc.perform(post("/api/v1/tickets/" + ticket1Id + "/payments/" + paymentId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Nhập nhầm số tiền"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paidAmount").value(0))
                .andExpect(jsonPath("$.debtAmount").value(500000));

        // 11. Xuất biên nhận PDF
        byte[] pdfBytes = mockMvc.perform(get("/api/v1/tickets/" + ticket1Id + "/receipt.pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(pdfBytes.length).isGreaterThan(500);
        assertThat(new String(pdfBytes, 0, 4)).isEqualTo("%PDF");

        // 12. Kiểm tra số lượng SQL query của GET /api/v1/tickets không vượt ngưỡng (chống N+1)
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        mockMvc.perform(get("/api/v1/tickets")
                        .param("page", "0")
                        .param("size", "20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2));
        long queryCount = stats.getPrepareStatementCount();
        assertThat(queryCount).isLessThanOrEqualTo(3L);
    }

    private long createEmployee(String token, String code, String fullName, String phone) throws Exception {
        String res = mockMvc.perform(post("/api/v1/employees")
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
        return objectMapper.readTree(res).get("id").asLong();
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

    private long createCustomer(String token, String name, String phone, String address, boolean expectDuplicate) throws Exception {
        String res = mockMvc.perform(post("/api/v1/customers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name,
                                "phone", phone,
                                "address", address
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.duplicatePhoneWarning").value(expectDuplicate))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("customer").get("id").asLong();
    }

    private JsonNode createTicket(String token, long customerId, String deviceType, String brand, String problem) throws Exception {
        String res = mockMvc.perform(post("/api/v1/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "customerId", customerId,
                                "deviceType", deviceType,
                                "deviceBrand", brand,
                                "problemDescription", problem
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res);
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
