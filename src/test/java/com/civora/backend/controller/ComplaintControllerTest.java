package com.civora.backend.controller;

import com.civora.backend.config.GlobalExceptionHandler;
import com.civora.backend.config.SecurityConfig;
import com.civora.backend.dto.CitizenSummaryResponse;
import com.civora.backend.dto.ComplaintResponse;
import com.civora.backend.dto.TimelineEntryResponse;
import com.civora.backend.service.ComplaintException;
import com.civora.backend.service.ComplaintService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ComplaintController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class ComplaintControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ComplaintService complaintService;

    private ComplaintResponse sampleResponse() {
        return ComplaintResponse.builder()
                .id(1L)
                .complaintCode("CVR-2026-00001")
                .title("Broken streetlight near North Avenue")
                .description("Three LED streetlights near the bus stop have been off for nights.")
                .category("Streetlight Failure")
                .location("Ward 12, North Avenue")
                .status("Submitted")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .citizen(CitizenSummaryResponse.builder()
                        .id(3L)
                        .fullName("Aarav Mehta")
                        .email("aarav@civora.demo")
                        .mobile("9876543210")
                        .address("Ward 12")
                        .build())
                .timeline(List.of(TimelineEntryResponse.builder()
                        .id(1L)
                        .status("Submitted")
                        .message("Complaint submitted and queued for verification.")
                        .timestamp(LocalDateTime.now())
                        .build()))
                .build();
    }

    @Test
    void createComplaintJsonReturns201() throws Exception {
        when(complaintService.createComplaint(any(), eq(null))).thenReturn(sampleResponse());

        String json = """
                {
                  "userId": 3,
                  "title": "Broken streetlight near North Avenue",
                  "description": "Three LED streetlights near the bus stop have been off for nights.",
                  "category": "Streetlight Failure",
                  "location": "Ward 12, North Avenue"
                }
                """;

        mockMvc.perform(post("/api/complaints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.complaintCode").value("CVR-2026-00001"))
                .andExpect(jsonPath("$.status").value("Submitted"))
                .andExpect(jsonPath("$.citizen.password").doesNotExist());
    }

    @Test
    void createComplaintMultipartReturns201() throws Exception {
        ComplaintResponse withImage = sampleResponse();
        withImage.setImagePath("/uploads/photo.png");
        when(complaintService.createComplaint(any(), any())).thenReturn(withImage);

        MockMultipartFile image = new MockMultipartFile(
                "image",
                "photo.png",
                "image/png",
                new byte[]{1, 2, 3}
        );

        mockMvc.perform(multipart("/api/complaints")
                        .file(image)
                        .param("userId", "3")
                        .param("title", "Broken streetlight near North Avenue")
                        .param("description", "Three LED streetlights near the bus stop have been off for nights.")
                        .param("category", "Streetlight Failure")
                        .param("location", "Ward 12, North Avenue"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imagePath").value("/uploads/photo.png"));
    }

    @Test
    void createComplaintValidationFailureReturnsExistingErrorFormat() throws Exception {
        String invalidJson = """
                {
                  "userId": 3,
                  "title": "Bad",
                  "description": "Too short",
                  "category": "",
                  "location": "A"
                }
                """;

        mockMvc.perform(post("/api/complaints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.description").exists())
                .andExpect(jsonPath("$.fieldErrors.category").exists())
                .andExpect(jsonPath("$.fieldErrors.location").exists());
    }

    @Test
    void getMissingComplaintReturns404Json() throws Exception {
        when(complaintService.getComplaintById("999"))
                .thenThrow(new ComplaintException(HttpStatus.NOT_FOUND, "Complaint not found with id: 999"));

        mockMvc.perform(get("/api/complaints/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Complaint not found with id: 999"));
    }

    @Test
    void verifyEndpointWorksWithoutBody() throws Exception {
        ComplaintResponse verified = sampleResponse();
        verified.setStatus("Verified");
        when(complaintService.verifyComplaint(eq("1"), eq(null))).thenReturn(verified);

        mockMvc.perform(put("/api/complaints/1/verify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Verified"));
    }
}
