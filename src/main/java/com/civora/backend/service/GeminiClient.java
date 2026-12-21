package com.civora.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class GeminiClient {

    private static final String GEMINI_GENERATE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent";
    private static final String DEFAULT_MODEL = "gemini-3.8-flash";
    private static final String PLACEHOLDER_KEY = "YOUR_GEMINI_KEY_HERE";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final RestClient restClient;
    private final String apiKey;
    private final String model;
    private final Environment environment;

    @Autowired
    public GeminiClient(
            @Value("${gemini.api.key:}") String apiKey,
            @Value("${gemini.model:" + DEFAULT_MODEL + "}") String model,
            Environment environment
    ) {
        this(buildDefaultRestClient(), apiKey, model, environment);
    }

    GeminiClient(RestClient restClient, String apiKey, String model, Environment environment) {
        this.restClient = restClient;
        this.apiKey = apiKey;
        this.model = model;
        this.environment = environment;
    }

    private static RestClient buildDefaultRestClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(TIMEOUT);
        requestFactory.setReadTimeout(TIMEOUT);
        return RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    public String generateJsonContent(String prompt) {
        String effectiveKey = resolveApiKey();
        if (effectiveKey == null) {
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI classification service is not configured. Please set a valid Gemini API key."
            );
        }

        URI upstreamUri = buildGenerateUri();
        Map<String, Object> requestBody = Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(Map.of("text", prompt)))
                ),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "temperature", 0.1
                )
        );

        try {
            JsonNode response = restClient.post()
                    .uri(upstreamUri)
                    .header("x-goog-api-key", effectiveKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(JsonNode.class);

            return extractTextFromResponse(response);
        } catch (AiServiceException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            int statusCode = ex.getStatusCode().value();
            log.warn("Gemini API returned HTTP {} for URL {}: {}",
                    statusCode, upstreamUri, ex.getResponseBodyAsString());
            if (statusCode == 429) {
                throw new AiServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "AI classification service is temporarily rate-limited. Please try again shortly.",
                        ex
                );
            }
            if (statusCode == 401 || statusCode == 403) {
                throw new AiServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "AI classification service authentication failed. Please check the Gemini API key.",
                        ex
                );
            }
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI classification service failed with upstream status " + statusCode + ".",
                    ex
            );
        } catch (ResourceAccessException ex) {
            log.warn("Gemini API request timed out or could not be reached for URL {}: {}",
                    upstreamUri, ex.getMessage());
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI classification service timed out or could not be reached. Please try again.",
                    ex
            );
        } catch (RestClientException ex) {
            log.warn("Gemini API client error for URL {}: {}",
                    upstreamUri, ex.getMessage());
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI classification service is temporarily unavailable. Please try again.",
                    ex
            );
        }
    }

    private URI buildGenerateUri() {
        String effectiveModel = normalizeModel(model);
        return UriComponentsBuilder.fromUriString(GEMINI_GENERATE_URL)
                .buildAndExpand(effectiveModel)
                .encode()
                .toUri();
    }

    private String normalizeModel(String rawModel) {
        String candidate = rawModel == null ? "" : rawModel.trim();
        candidate = candidate.replaceAll("^/+|/+$", "");
        if (candidate.startsWith("models/")) {
            candidate = candidate.substring("models/".length()).replaceAll("^/+", "");
        }
        return candidate.isBlank() ? DEFAULT_MODEL : candidate;
    }

    private String resolveApiKey() {
        if (isUsableKey(apiKey)) {
            return apiKey.trim();
        }
        if (environment != null) {
            String envKey = environment.getProperty("GEMINI_API_KEY");
            if (isUsableKey(envKey)) {
                return envKey.trim();
            }
        }
        return null;
    }

    private boolean isUsableKey(String key) {
        return key != null && !key.isBlank() && !PLACEHOLDER_KEY.equals(key.trim());
    }

    private String extractTextFromResponse(JsonNode response) {
        if (response == null) {
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI classification service returned an empty response."
            );
        }
        JsonNode candidates = response.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI classification service returned no candidates."
            );
        }
        JsonNode parts = candidates.get(0).path("content").path("parts");
        if (!parts.isArray() || parts.isEmpty()) {
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI classification service returned no content parts."
            );
        }
        String text = parts.get(0).path("text").asText(null);
        if (text == null || text.isBlank()) {
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI classification service returned blank content."
            );
        }
        return text;
    }
}
