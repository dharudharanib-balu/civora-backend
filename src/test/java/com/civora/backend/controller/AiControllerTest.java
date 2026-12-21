package com.civora.backend.controller;

import com.civora.backend.config.GlobalExceptionHandler;
import com.civora.backend.config.SecurityConfig;
import com.civora.backend.dto.AiClassifyResponse;
import com.civora.backend.service.AiClassificationService;
import com.civora.backend.service.AiServiceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AiController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class AiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AiClassificationService aiClassificationService;

    @Test
    void classifyReturns200WithClassificationPayload() throws Exception {
        when(aiClassificationService.classify(any())).thenReturn(
                AiClassifyResponse.builder()
                        .category("Streetlight Failure")
                        .department("Electricity")
                        .title("Broken streetlight near bus stop")
                        .language("en")
                        .build()
        );

        String json = """
                {
                  "description": "The streetlight near the North Avenue bus stop has been off for three nights."
                }
                """;

        mockMvc.perform(post("/api/ai/classify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").value("Streetlight Failure"))
                .andExpect(jsonPath("$.department").value("Electricity"))
                .andExpect(jsonPath("$.title").value("Broken streetlight near bus stop"))
                .andExpect(jsonPath("$.language").value("en"));
    }

    @Test
    void classifyValidationFailureReturns400InExistingErrorFormat() throws Exception {
        String invalidJson = """
                {
                  "description": "Too short"
                }
                """;

        mockMvc.perform(post("/api/ai/classify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.description").exists());
    }

    @Test
    void classifyFailureReturns503InExistingErrorFormat() throws Exception {
        when(aiClassificationService.classify(any()))
                .thenThrow(new AiServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "AI classification service is temporarily unavailable. Please try again."
                ));

        String json = """
                {
                  "description": "Water is leaking continuously from the underground pipe near Ward 4."
                }
                """;

        mockMvc.perform(post("/api/ai/classify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("Service Unavailable"))
                .andExpect(jsonPath("$.message").value("AI classification service is temporarily unavailable. Please try again."))
                .andExpect(jsonPath("$.path").value("/api/ai/classify"));
    }
}
