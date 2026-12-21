package com.civora.backend.service;

import com.civora.backend.dto.AiClassifyRequest;
import com.civora.backend.dto.AiClassifyResponse;
import com.civora.backend.entity.ComplaintCategory;
import com.civora.backend.entity.Department;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AiClassificationService {

    private static final int MAX_TITLE_WORDS = 8;
    private static final Map<ComplaintCategory, Department> CATEGORY_DEFAULT_DEPARTMENT = Map.of(
            ComplaintCategory.ROAD_DAMAGE, Department.ROADS,
            ComplaintCategory.STREETLIGHT_FAILURE, Department.ELECTRICITY,
            ComplaintCategory.WATER_LEAKAGE, Department.WATER_SUPPLY,
            ComplaintCategory.GARBAGE_PROBLEM, Department.SANITATION,
            ComplaintCategory.DRAINAGE_ISSUE, Department.DRAINAGE,
            ComplaintCategory.OTHER, Department.SANITATION
    );

    private final GeminiClient geminiClient;
    private final ObjectMapper objectMapper;

    public AiClassifyResponse classify(AiClassifyRequest request) {
        String description = request.getDescription().trim();
        String prompt = buildPrompt(description);
        String rawJson = geminiClient.generateJsonContent(prompt);
        return parseAndNormalize(rawJson, description);
    }

    private String buildPrompt(String description) {
        return """
                You are a municipal grievance classification assistant for CIVORA.
                Analyze the citizen complaint description below (written in Tamil or English) and return ONLY a JSON object with exactly these 4 fields:
                - "category": must be exactly one of ["Road Damage", "Streetlight Failure", "Water Leakage", "Garbage Problem", "Drainage Issue", "Other"]
                - "department": must be exactly one of ["Roads", "Electricity", "Water Supply", "Sanitation", "Drainage"]
                - "title": a concise English summary title of at most 8 words
                - "language": "ta" if the description is in Tamil, or "en" if the description is in English

                Complaint description:
                %s
                """.formatted(description);
    }

    private AiClassifyResponse parseAndNormalize(String rawJson, String originalDescription) {
        String cleaned = stripCodeFences(rawJson);
        JsonNode root;
        try {
            root = objectMapper.readTree(cleaned);
        } catch (JsonProcessingException ex) {
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI classification service returned invalid JSON.",
                    ex
            );
        }

        if (root == null || !root.isObject()) {
            throw new AiServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI classification service returned an unexpected response format."
            );
        }

        ComplaintCategory category = normalizeCategory(textOrNull(root, "category"));
        Department department = normalizeDepartment(
                textOrNull(root, "department"),
                category,
                originalDescription
        );
        String title = normalizeTitle(textOrNull(root, "title"), category);
        String language = normalizeLanguage(textOrNull(root, "language"), originalDescription);

        return AiClassifyResponse.builder()
                .category(category.getLabel())
                .department(department.getLabel())
                .title(title)
                .language(language)
                .build();
    }

    private ComplaintCategory normalizeCategory(String rawCategory) {
        if (rawCategory == null || rawCategory.isBlank()) {
            return ComplaintCategory.OTHER;
        }
        try {
            return ComplaintCategory.fromValue(rawCategory);
        } catch (IllegalArgumentException ex) {
            return ComplaintCategory.OTHER;
        }
    }

    private Department normalizeDepartment(
            String rawDepartment,
            ComplaintCategory resolvedCategory,
            String description
    ) {
        if (rawDepartment != null && !rawDepartment.isBlank()) {
            try {
                return Department.fromValue(rawDepartment);
            } catch (IllegalArgumentException ignored) {
                Department byHint = inferDepartmentFromText(rawDepartment);
                if (byHint != null) {
                    return byHint;
                }
            }
        }

        if (resolvedCategory != ComplaintCategory.OTHER) {
            return CATEGORY_DEFAULT_DEPARTMENT.get(resolvedCategory);
        }

        Department fromDescription = inferDepartmentFromText(description);
        return fromDescription != null ? fromDescription : Department.SANITATION;
    }

    private Department inferDepartmentFromText(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if (containsAny(lower, "road", "pothole", "asphalt", "street", "pavement", "highway", "bridge", "traffic")) {
            return Department.ROADS;
        }
        if (containsAny(lower, "electr", "light", "lamp", "pole", "power", "wire", "transformer")) {
            return Department.ELECTRICITY;
        }
        if (containsAny(lower, "water", "pipe", "leak", "tap", "supply", "borewell", "tank")) {
            return Department.WATER_SUPPLY;
        }
        if (containsAny(lower, "drain", "sew", "gutter", "storm", "clog", "overflow", "manhole")) {
            return Department.DRAINAGE;
        }
        if (containsAny(lower, "sanit", "garb", "waste", "trash", "bin", "clean", "litter", "sweeping")) {
            return Department.SANITATION;
        }
        return null;
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String normalizeTitle(String rawTitle, ComplaintCategory category) {
        if (rawTitle == null || rawTitle.isBlank()) {
            return category.getLabel() + " Report";
        }
        String normalized = rawTitle.trim().replaceAll("\\s+", " ");
        String[] words = normalized.split(" ");
        if (words.length <= MAX_TITLE_WORDS) {
            return normalized;
        }
        return String.join(" ", Arrays.copyOfRange(words, 0, MAX_TITLE_WORDS));
    }

    private String normalizeLanguage(String rawLanguage, String originalDescription) {
        if (rawLanguage != null && !rawLanguage.isBlank()) {
            String lower = rawLanguage.trim().toLowerCase(Locale.ROOT);
            if ("ta".equals(lower) || "tamil".equals(lower)) {
                return "ta";
            }
            if ("en".equals(lower) || "english".equals(lower)) {
                return "en";
            }
        }
        return containsTamilCharacters(originalDescription) ? "ta" : "en";
    }

    private boolean containsTamilCharacters(String text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch >= '\u0B80' && ch <= '\u0BFF') {
                return true;
            }
        }
        return false;
    }

    private String stripCodeFences(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline != -1) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private String textOrNull(JsonNode root, String field) {
        JsonNode child = root.get(field);
        if (child == null || child.isNull() || !child.isValueNode()) {
            return null;
        }
        return child.asText();
    }
}
