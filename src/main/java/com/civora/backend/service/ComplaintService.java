package com.civora.backend.service;

import com.civora.backend.dto.AssignComplaintRequest;
import com.civora.backend.dto.CitizenSummaryResponse;
import com.civora.backend.dto.ComplaintResponse;
import com.civora.backend.dto.CreateComplaintRequest;
import com.civora.backend.dto.TimelineEntryResponse;
import com.civora.backend.dto.UpdateComplaintStatusRequest;
import com.civora.backend.dto.VerifyComplaintRequest;
import com.civora.backend.entity.Complaint;
import com.civora.backend.entity.ComplaintCategory;
import com.civora.backend.entity.ComplaintStatus;
import com.civora.backend.entity.Department;
import com.civora.backend.entity.TimelineEntry;
import com.civora.backend.entity.User;
import com.civora.backend.repository.ComplaintRepository;
import com.civora.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ComplaintService {

    private final ComplaintRepository complaintRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    @Transactional
    public ComplaintResponse createComplaint(CreateComplaintRequest request, MultipartFile image) {
        User citizen = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ComplaintException(
                        HttpStatus.NOT_FOUND,
                        "Citizen user not found with id: " + request.getUserId()
                ));

        ComplaintCategory category = parseCategory(request.getCategory());
        String imagePath = fileStorageService.storeComplaintImage(image);
        LocalDateTime now = LocalDateTime.now();

        Complaint complaint = Complaint.builder()
                .complaintCode(generateUniqueComplaintCode())
                .title(request.getTitle().trim())
                .description(request.getDescription().trim())
                .category(category)
                .location(request.getLocation().trim())
                .imagePath(imagePath)
                .status(ComplaintStatus.SUBMITTED)
                .assignedDepartment(null)
                .remarks(null)
                .createdAt(now)
                .updatedAt(now)
                .citizen(citizen)
                .build();

        complaint.addTimelineEntry(
                ComplaintStatus.SUBMITTED,
                "Complaint submitted and queued for verification.",
                now
        );

        Complaint saved = complaintRepository.save(complaint);
        return toComplaintResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getComplaints(
            Long userId,
            String search,
            String category,
            String status
    ) {
        ComplaintCategory parsedCategory = parseOptionalCategory(category);
        ComplaintStatus parsedStatus = parseOptionalStatus(status);
        String normalizedSearch = (search == null || search.trim().isEmpty()) ? null : search.trim();

        return complaintRepository.searchComplaints(userId, parsedCategory, parsedStatus, normalizedSearch)
                .stream()
                .map(this::toComplaintResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ComplaintResponse getComplaintById(String idOrCode) {
        Complaint complaint = findComplaintOrThrow(idOrCode);
        return toComplaintResponse(complaint);
    }

    @Transactional
    public ComplaintResponse verifyComplaint(String idOrCode, VerifyComplaintRequest request) {
        Complaint complaint = findComplaintOrThrow(idOrCode);

        if (complaint.getStatus() != ComplaintStatus.SUBMITTED) {
            throw new ComplaintException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid status transition: complaint is currently '"
                            + complaint.getStatus().getLabel()
                            + "' and can only be verified from 'Submitted'."
            );
        }

        LocalDateTime now = LocalDateTime.now();
        String customRemarks = extractTrimmedOrNull(request != null ? request.getRemarks() : null);
        String timelineMessage = customRemarks != null
                ? "Complaint verified by admin. Remarks: " + customRemarks
                : "Complaint verified by admin and ready for department assignment.";

        complaint.setStatus(ComplaintStatus.VERIFIED);
        if (customRemarks != null) {
            complaint.setRemarks(customRemarks);
        }
        complaint.setUpdatedAt(now);
        complaint.addTimelineEntry(ComplaintStatus.VERIFIED, timelineMessage, now);

        Complaint saved = complaintRepository.save(complaint);
        return toComplaintResponse(saved);
    }

    @Transactional
    public ComplaintResponse assignComplaint(String idOrCode, AssignComplaintRequest request) {
        Complaint complaint = findComplaintOrThrow(idOrCode);

        if (complaint.getStatus() != ComplaintStatus.VERIFIED) {
            throw new ComplaintException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid status transition: complaint is currently '"
                            + complaint.getStatus().getLabel()
                            + "' and must be 'Verified' before assigning a department."
            );
        }

        Department department = parseDepartment(request.getDepartment());
        LocalDateTime now = LocalDateTime.now();
        String customRemarks = extractTrimmedOrNull(request.getRemarks());
        String timelineMessage = "Assigned to " + department.getLabel() + " department."
                + (customRemarks != null ? " Remarks: " + customRemarks : "");

        complaint.setAssignedDepartment(department);
        complaint.setStatus(ComplaintStatus.ASSIGNED);
        if (customRemarks != null) {
            complaint.setRemarks(customRemarks);
        }
        complaint.setUpdatedAt(now);
        complaint.addTimelineEntry(ComplaintStatus.ASSIGNED, timelineMessage, now);

        Complaint saved = complaintRepository.save(complaint);
        return toComplaintResponse(saved);
    }

    @Transactional
    public ComplaintResponse updateComplaintStatus(String idOrCode, UpdateComplaintStatusRequest request) {
        Complaint complaint = findComplaintOrThrow(idOrCode);
        ComplaintStatus targetStatus = parseStatus(request.getStatus());

        if (targetStatus != ComplaintStatus.IN_PROGRESS && targetStatus != ComplaintStatus.RESOLVED) {
            throw new ComplaintException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid target status '" + targetStatus.getLabel()
                            + "'. Officer updates only allow 'In Progress' or 'Resolved'.",
                    Map.of("status", "Target status must be 'In Progress' or 'Resolved'.")
            );
        }

        if (targetStatus == ComplaintStatus.IN_PROGRESS
                && complaint.getStatus() != ComplaintStatus.ASSIGNED) {
            throw new ComplaintException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid status transition: cannot move from '"
                            + complaint.getStatus().getLabel()
                            + "' to 'In Progress'. Complaint must be 'Assigned' first."
            );
        }

        if (targetStatus == ComplaintStatus.RESOLVED
                && complaint.getStatus() != ComplaintStatus.IN_PROGRESS) {
            throw new ComplaintException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid status transition: cannot move from '"
                            + complaint.getStatus().getLabel()
                            + "' to 'Resolved'. Complaint must be 'In Progress' first."
            );
        }

        String trimmedRemarks = extractTrimmedOrNull(request.getRemarks());
        if (targetStatus == ComplaintStatus.RESOLVED && trimmedRemarks == null) {
            throw new ComplaintException(
                    HttpStatus.BAD_REQUEST,
                    "Officer remarks are required when marking a complaint as Resolved.",
                    Map.of("remarks", "Remarks are required when marking a complaint as Resolved.")
            );
        }

        LocalDateTime now = LocalDateTime.now();
        complaint.setStatus(targetStatus);
        if (trimmedRemarks != null) {
            complaint.setRemarks(trimmedRemarks);
        }
        complaint.setUpdatedAt(now);

        String timelineMessage = trimmedRemarks != null
                ? "Status updated to " + targetStatus.getLabel() + ". Remarks: " + trimmedRemarks
                : "Complaint marked In Progress by officer.";
        complaint.addTimelineEntry(targetStatus, timelineMessage, now);

        Complaint saved = complaintRepository.save(complaint);
        return toComplaintResponse(saved);
    }

    private Complaint findComplaintOrThrow(String idOrCode) {
        if (idOrCode == null || idOrCode.trim().isEmpty()) {
            throw new ComplaintException(HttpStatus.NOT_FOUND, "Complaint not found.");
        }

        String trimmed = idOrCode.trim();
        if (trimmed.matches("^\\d+$")) {
            Long id = Long.parseLong(trimmed);
            return complaintRepository.findById(id)
                    .orElseThrow(() -> new ComplaintException(
                            HttpStatus.NOT_FOUND,
                            "Complaint not found with id: " + trimmed
                    ));
        }

        return complaintRepository.findByComplaintCodeIgnoreCase(trimmed)
                .orElseThrow(() -> new ComplaintException(
                        HttpStatus.NOT_FOUND,
                        "Complaint not found with id: " + trimmed
                ));
    }

    private String generateUniqueComplaintCode() {
        long nextNumber = complaintRepository.findTopByOrderByIdDesc()
                .map(c -> c.getId() + 1L)
                .orElse(1L);

        String candidate = String.format("CVR-2026-%05d", nextNumber);
        while (complaintRepository.existsByComplaintCode(candidate)) {
            nextNumber++;
            candidate = String.format("CVR-2026-%05d", nextNumber);
        }
        return candidate;
    }

    private ComplaintCategory parseCategory(String rawCategory) {
        try {
            return ComplaintCategory.fromValue(rawCategory);
        } catch (IllegalArgumentException ex) {
            throw new ComplaintException(
                    HttpStatus.BAD_REQUEST,
                    ex.getMessage(),
                    Map.of("category", ex.getMessage())
            );
        }
    }

    private ComplaintCategory parseOptionalCategory(String rawCategory) {
        if (rawCategory == null || rawCategory.trim().isEmpty()
                || "all".equalsIgnoreCase(rawCategory.trim())) {
            return null;
        }
        return parseCategory(rawCategory);
    }

    private ComplaintStatus parseStatus(String rawStatus) {
        try {
            return ComplaintStatus.fromValue(rawStatus);
        } catch (IllegalArgumentException ex) {
            throw new ComplaintException(
                    HttpStatus.BAD_REQUEST,
                    ex.getMessage(),
                    Map.of("status", ex.getMessage())
            );
        }
    }

    private ComplaintStatus parseOptionalStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.trim().isEmpty()
                || "all".equalsIgnoreCase(rawStatus.trim())) {
            return null;
        }
        return parseStatus(rawStatus);
    }

    private Department parseDepartment(String rawDepartment) {
        try {
            return Department.fromValue(rawDepartment);
        } catch (IllegalArgumentException ex) {
            throw new ComplaintException(
                    HttpStatus.BAD_REQUEST,
                    ex.getMessage(),
                    Map.of("department", ex.getMessage())
            );
        }
    }

    private String extractTrimmedOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ComplaintResponse toComplaintResponse(Complaint complaint) {
        User citizen = complaint.getCitizen();
        CitizenSummaryResponse citizenDto = CitizenSummaryResponse.builder()
                .id(citizen.getId())
                .fullName(citizen.getFullName())
                .email(citizen.getEmail())
                .mobile(citizen.getMobile())
                .address(citizen.getAddress())
                .build();

        List<TimelineEntryResponse> timelineDtos = complaint.getTimeline()
                .stream()
                .map(this::toTimelineResponse)
                .toList();

        return ComplaintResponse.builder()
                .id(complaint.getId())
                .complaintCode(complaint.getComplaintCode())
                .title(complaint.getTitle())
                .description(complaint.getDescription())
                .category(complaint.getCategory().getLabel())
                .location(complaint.getLocation())
                .imagePath(complaint.getImagePath())
                .status(complaint.getStatus().getLabel())
                .assignedDepartment(
                        complaint.getAssignedDepartment() != null
                                ? complaint.getAssignedDepartment().getLabel()
                                : null
                )
                .remarks(complaint.getRemarks())
                .createdAt(complaint.getCreatedAt())
                .updatedAt(complaint.getUpdatedAt())
                .citizen(citizenDto)
                .timeline(timelineDtos)
                .build();
    }

    private TimelineEntryResponse toTimelineResponse(TimelineEntry entry) {
        return TimelineEntryResponse.builder()
                .id(entry.getId())
                .status(entry.getStatus().getLabel())
                .message(entry.getMessage())
                .timestamp(entry.getTimestamp())
                .build();
    }
}
