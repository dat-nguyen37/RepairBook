package com.repairbook.expense;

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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExpenseClaimIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void fullExpenseClaimWorkflowValidationIdempotencyPermissionsAndQueryCount() throws Exception {
        String ownerToken = login("owner", "Owner@123456");

        long emp1Id = createEmployee(ownerToken, "NV_HU1", "Phạm Văn Chi 1", "0905111222");
        long emp2Id = createEmployee(ownerToken, "NV_HU2", "Lê Văn Chi 2", "0905333444");
        createUser(ownerToken, "tho_hu1", "Pass@12345", "EMPLOYEE", emp1Id);
        createUser(ownerToken, "tho_hu2", "Pass@12345", "EMPLOYEE", emp2Id);
        String emp1Token = login("tho_hu1", "Pass@12345");
        String emp2Token = login("tho_hu2", "Pass@12345");

        byte[] validPng = createSamplePng();

        // 1. Nhân viên gửi hoàn ứng thiếu ảnh -> 400 ATTACHMENT_REQUIRED
        mockMvc.perform(multipart("/api/v1/expense-claims")
                        .param("description", "Mua gas R32")
                        .param("amount", "250000")
                        .param("spentOn", "2026-12-10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ATTACHMENT_REQUIRED"));

        // 2. Nhân viên upload file giả mạo đuôi .jpg -> 400 INVALID_FILE_TYPE
        MockMultipartFile spoofed = new MockMultipartFile(
                "files",
                "fake-invoice.jpg",
                "image/jpeg",
                "not a real jpeg content!".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/expense-claims")
                        .file(spoofed)
                        .param("description", "Mua vật tư giả mạo")
                        .param("amount", "100000")
                        .param("spentOn", "2026-12-10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FILE_TYPE"));

        // 3. Nhân viên 1 gửi hoàn ứng hợp lệ kèm ảnh PNG thật -> 201 SUBMITTED + tạo thumbnail
        MockMultipartFile realPng = new MockMultipartFile("files", "hoadon.png", "image/png", validPng);
        String claim1Json = mockMvc.perform(multipart("/api/v1/expense-claims")
                        .file(realPng)
                        .param("description", "Mua ống đồng 3m và băng cuốn")
                        .param("amount", "320000")
                        .param("spentOn", "2026-12-11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.claim.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.claim.source").value("SELF"))
                .andExpect(jsonPath("$.claim.amount").value(320000))
                .andExpect(jsonPath("$.attachments.length()").value(1))
                .andExpect(jsonPath("$.attachments[0].hasThumbnail").value(true))
                .andReturn().getResponse().getContentAsString();
        JsonNode claim1Node = objectMapper.readTree(claim1Json);
        long claim1Id = claim1Node.get("claim").get("id").asLong();
        long claim1Version = claim1Node.get("claim").get("version").asLong();
        long attachmentId = claim1Node.get("attachments").get(0).get("id").asLong();

        // 4. Phân quyền xem & tải ảnh: emp1 tải được, emp2 bị 403
        mockMvc.perform(get("/api/v1/expense-claims/" + claim1Id + "/attachments/" + attachmentId)
                        .param("thumbnail", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG));

        mockMvc.perform(get("/api/v1/expense-claims/" + claim1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp2Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/expense-claims/" + claim1Id + "/attachments/" + attachmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp2Token))
                .andExpect(status().isForbidden());

        // 5. Nhân viên không được tự duyệt -> 403
        mockMvc.perform(post("/api/v1/expense-claims/" + claim1Id + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isForbidden());

        // 6. Chủ duyệt với version sai -> 409; duyệt đúng -> APPROVED; duyệt lần 2 -> idempotent 200 APPROVED
        mockMvc.perform(post("/api/v1/expense-claims/" + claim1Id + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("version", claim1Version + 99))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"));

        mockMvc.perform(post("/api/v1/expense-claims/" + claim1Id + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("version", claim1Version))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claim.status").value("APPROVED"));

        // Duyệt lại lần 2 -> idempotent, vẫn trả 200 APPROVED
        mockMvc.perform(post("/api/v1/expense-claims/" + claim1Id + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claim.status").value("APPROVED"));

        // 7. Nhân viên 1 gửi thêm 2 đề nghị: 1 cái bị từ chối (thiếu lý do -> 400, đủ lý do -> REJECTED), 1 cái tự hủy -> CANCELLED
        String claim2Json = mockMvc.perform(multipart("/api/v1/expense-claims")
                        .file(new MockMultipartFile("files", "bill2.png", "image/png", validPng))
                        .param("description", "Mua kìm bấm")
                        .param("amount", "150000")
                        .param("spentOn", "2026-12-12")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long claim2Id = objectMapper.readTree(claim2Json).get("claim").get("id").asLong();

        mockMvc.perform(post("/api/v1/expense-claims/" + claim2Id + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "   "))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/expense-claims/" + claim2Id + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Hóa đơn mờ không rõ số tiền"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claim.status").value("REJECTED"))
                .andExpect(jsonPath("$.claim.rejectReason").value("Hóa đơn mờ không rõ số tiền"));

        String claim3Json = mockMvc.perform(multipart("/api/v1/expense-claims")
                        .file(new MockMultipartFile("files", "bill3.png", "image/png", validPng))
                        .param("description", "Gửi nhầm số tiền")
                        .param("amount", "99000")
                        .param("spentOn", "2026-12-12")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long claim3Id = objectMapper.readTree(claim3Json).get("claim").get("id").asLong();

        mockMvc.perform(post("/api/v1/expense-claims/" + claim3Id + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claim.status").value("CANCELLED"));

        // 8. Quản lý tạo hộ + duyệt ngay trong 1 bước (không bắt buộc ảnh)
        mockMvc.perform(multipart("/api/v1/expense-claims")
                        .param("employeeId", String.valueOf(emp2Id))
                        .param("description", "Mua tụ điện cho thợ không dùng app")
                        .param("amount", "180000")
                        .param("spentOn", "2026-12-14")
                        .param("autoApprove", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.claim.status").value("APPROVED"))
                .andExpect(jsonPath("$.claim.source").value("MANAGER"))
                .andExpect(jsonPath("$.claim.employeeId").value(emp2Id));

        // 9. Kiểm tra phân quyền danh sách & chống N+1
        mockMvc.perform(get("/api/v1/expense-claims")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + emp2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1));

        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();

        mockMvc.perform(get("/api/v1/expense-claims")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(4));

        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(3);
    }

    private byte[] createSamplePng() throws Exception {
        BufferedImage img = new BufferedImage(80, 60, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 80, 60);
        g.setColor(Color.BLUE);
        g.drawRect(10, 10, 60, 40);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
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
