package com.civora.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplaintResponse {
    private Long id;
    private String complaintCode;
    private String title;
    private String description;
    private String category;
    private String location;
    private String imagePath;
    private String status;
    private String assignedDepartment;
    private String remarks;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private CitizenSummaryResponse citizen;
    private List<TimelineEntryResponse> timeline;
}
