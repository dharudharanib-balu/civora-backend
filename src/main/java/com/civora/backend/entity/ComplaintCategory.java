package com.civora.backend.entity;

import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;
import java.util.Locale;

@Getter
public enum ComplaintCategory {
    ROAD_DAMAGE("Road Damage"),
    STREETLIGHT_FAILURE("Streetlight Failure"),
    WATER_LEAKAGE("Water Leakage"),
    GARBAGE_PROBLEM("Garbage Problem"),
    DRAINAGE_ISSUE("Drainage Issue"),
    OTHER("Other");

    private final String label;

    ComplaintCategory(String label) {
        this.label = label;
    }

    @JsonValue
    public String getLabel() {
        return label;
    }

    public static ComplaintCategory fromValue(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException("Category is required.");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(c -> c.label.toLowerCase(Locale.ROOT).equals(normalized)
                        || c.name().toLowerCase(Locale.ROOT).equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid category '" + raw + "'. Allowed categories: "
                                + "Road Damage, Streetlight Failure, Water Leakage, Garbage Problem, Drainage Issue, Other."
                ));
    }
}
