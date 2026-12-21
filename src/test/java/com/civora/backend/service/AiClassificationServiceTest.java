package com.civora.backend.service;

import com.civora.backend.dto.AiClassifyRequest;
import com.civora.backend.dto.AiClassifyResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiClassificationServiceTest {

    @Mock
    private GeminiClient geminiClient;

    private AiClassificationService aiClassificationService;

    @BeforeEach
    void setUp() {
        aiClassificationService = new AiClassificationService(geminiClient, new ObjectMapper());
    }

    @Test
    void classifyReturnsNormalizedGeminiResponse() {
        when(geminiClient.generateJsonContent(anyString())).thenReturn("""
                {
                  "category": "Road Damage",
                  "department": "Roads",
                  "title": "Deep pothole near main bus stop",
                  "language": "en"
                }
                """);

        AiClassifyResponse response = aiClassificationService.classify(
                new AiClassifyRequest("There is a deep pothole right outside the main bus stop causing traffic.")
        );

        assertEquals("Road Damage", response.getCategory());
        assertEquals("Roads", response.getDepartment());
        assertEquals("Deep pothole near main bus stop", response.getTitle());
        assertEquals("en", response.getLanguage());
    }

    @Test
    void classifyNormalizesUnknownCategoryAndDepartmentAndLimitsTitleWords() {
        when(geminiClient.generateJsonContent(anyString())).thenReturn("""
                {
                  "category": "Transformer Sparking",
                  "department": "Power Grid Maintenance Board",
                  "title": "High voltage electric pole sparking dangerously near school gate area",
                  "language": "unknown"
                }
                """);

        AiClassifyResponse response = aiClassificationService.classify(
                new AiClassifyRequest("பள்ளி வாசல் அருகே மின் கம்பத்தில் தீப்பொறி வருகிறது.")
        );

        assertEquals("Other", response.getCategory());
        assertEquals("Electricity", response.getDepartment());
        assertEquals("ta", response.getLanguage());
        assertTrue(response.getTitle().split("\\s+").length <= 8);
    }

    @Test
    void classifyPropagatesServiceUnavailableWhenGeminiFails() {
        when(geminiClient.generateJsonContent(anyString()))
                .thenThrow(new AiServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "AI classification service timed out or could not be reached. Please try again."
                ));

        AiServiceException ex = assertThrows(
                AiServiceException.class,
                () -> aiClassificationService.classify(
                        new AiClassifyRequest("Streetlight near Ward 5 has not been working for three days.")
                )
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }

    @Test
    void classifyThrowsServiceUnavailableWhenGeminiReturnsInvalidJson() {
        when(geminiClient.generateJsonContent(anyString())).thenReturn("not-valid-json");

        AiServiceException ex = assertThrows(
                AiServiceException.class,
                () -> aiClassificationService.classify(
                        new AiClassifyRequest("Water pipe has been leaking near the market junction.")
                )
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }
}
