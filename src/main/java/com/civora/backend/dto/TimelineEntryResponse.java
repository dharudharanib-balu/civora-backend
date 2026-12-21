package com.civora.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TimelineEntryResponse {
    private Long id;
    private String status;
    private String message;
    private LocalDateTime timestamp;
}
