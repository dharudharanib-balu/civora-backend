package com.civora.backend.entity;

import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;
import java.util.Locale;

@Getter
public enum Department {
    ROADS("Roads"),
    ELECTRICITY("Electricity"),
    WATER_SUPPLY("Water Supply"),
    SANITATION("Sanitation"),
    DRAINAGE("Drainage");

    private final String label;

    Department(String label) {
        this.label = label;
    }

    @JsonValue
    public String getLabel() {
        return label;
    }

    public static Department fromValue(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException("Department is required.");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(d -> d.label.toLowerCase(Locale.ROOT).equals(normalized)
                        || d.name().toLowerCase(Locale.ROOT).equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid department '" + raw + "'. Allowed departments: "
                                + "Roads, Electricity, Water Supply, Sanitation, Drainage."
                ));
    }
}
