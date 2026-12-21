package com.civora.backend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(OutputCaptureExtension.class)
class GeminiClientTest {

    @Test
    void generateJsonContentSendsApiKeyHeaderAndParsesCandidateText() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = new GeminiClient(
                builder.build(),
                "test-gemini-key",
                "gemini-3.8-flash",
                new MockEnvironment()
        );

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-gemini-key"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andRespond(withSuccess("""
                        {
                          "candidates": [
                            {
                              "content": {
                                "parts": [
                                  {
                                    "text": "{\\"category\\":\\"Garbage Problem\\",\\"department\\":\\"Sanitation\\",\\"title\\":\\"Uncollected garbage pile on main street\\",\\"language\\":\\"en\\"}"
                                  }
                                ]
                              }
                            }
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        String result = client.generateJsonContent("Classify this");

        server.verify();
        assertEquals(
                "{\"category\":\"Garbage Problem\",\"department\":\"Sanitation\",\"title\":\"Uncollected garbage pile on main street\",\"language\":\"en\"}",
                result
        );
    }

    @Test
    void generateJsonContentThrows503WhenKeyIsPlaceholder() {
        GeminiClient client = new GeminiClient(
                RestClient.builder().build(),
                "YOUR_GEMINI_KEY_HERE",
                "gemini-3.8-flash",
                new MockEnvironment()
        );

        AiServiceException ex = assertThrows(
                AiServiceException.class,
                () -> client.generateJsonContent("Classify this")
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }

    @Test
    void generateJsonContentThrows503WhenRateLimited() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = new GeminiClient(
                builder.build(),
                "test-gemini-key",
                "gemini-3.8-flash",
                new MockEnvironment()
        );

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        AiServiceException ex = assertThrows(
                AiServiceException.class,
                () -> client.generateJsonContent("Classify this")
        );

        server.verify();
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }

    @Test
    void generateJsonContentNormalizesModelsPrefixWithoutEncodingColon() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = new GeminiClient(
                builder.build(),
                "test-gemini-key",
                "/models/gemini-2.5-flash/",
                new MockEnvironment()
        );

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "candidates": [
                            {
                              "content": {
                                "parts": [
                                  {
                                    "text": "{\\"category\\":\\"Other\\",\\"department\\":\\"Sanitation\\",\\"title\\":\\"Test\\",\\"language\\":\\"en\\"}"
                                  }
                                ]
                              }
                            }
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        String result = client.generateJsonContent("Classify this");

        server.verify();
        assertTrue(result.contains("\"category\":\"Other\""));
    }

    @Test
    void generateJsonContentLogsUpstreamUrlWithoutApiKeyAndBodyOnFailure(CapturedOutput output) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = new GeminiClient(
                builder.build(),
                "secret-gemini-api-key",
                "gemini-2.5-flash",
                new MockEnvironment()
        );

        String errorBody = "{\"error\":{\"code\":404,\"message\":\"Model not found\"}}";
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).body(errorBody).contentType(MediaType.APPLICATION_JSON));

        AiServiceException ex = assertThrows(
                AiServiceException.class,
                () -> client.generateJsonContent("Classify this")
        );

        server.verify();
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        assertEquals("AI classification service failed with upstream status 404.", ex.getMessage());
        String logs = output.getOut();
        assertTrue(logs.contains("WARN"));
        assertTrue(logs.contains("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"));
        assertTrue(logs.contains(errorBody));
        assertFalse(logs.contains("secret-gemini-api-key"));
    }
}
