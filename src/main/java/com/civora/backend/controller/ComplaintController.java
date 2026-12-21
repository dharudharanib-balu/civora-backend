package com.civora.backend.controller;

import com.civora.backend.dto.AssignComplaintRequest;
import com.civora.backend.dto.ComplaintResponse;
import com.civora.backend.dto.CreateComplaintRequest;
import com.civora.backend.dto.UpdateComplaintStatusRequest;
import com.civora.backend.dto.VerifyComplaintRequest;
import com.civora.backend.service.ComplaintService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/complaints")
@RequiredArgsConstructor
public class ComplaintController {

    private final ComplaintService complaintService;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ComplaintResponse> createComplaintJson(
            @Valid @RequestBody CreateComplaintRequest request
    ) {
        ComplaintResponse response = complaintService.createComplaint(request, null);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ComplaintResponse> createComplaintMultipart(
            @Valid @ModelAttribute CreateComplaintRequest request,
            @RequestParam(value = "image", required = false) MultipartFile image,
            @RequestParam(value = "file", required = false) MultipartFile file
    ) {
        MultipartFile upload = image != null ? image : file;
        ComplaintResponse response = complaintService.createComplaint(request, upload);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<ComplaintResponse>> getComplaints(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status
    ) {
        List<ComplaintResponse> responses = complaintService.getComplaints(userId, search, category, status);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ComplaintResponse> getComplaintById(@PathVariable String id) {
        ComplaintResponse response = complaintService.getComplaintById(id);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}/verify")
    public ResponseEntity<ComplaintResponse> verifyComplaint(
            @PathVariable String id,
            @Valid @RequestBody(required = false) VerifyComplaintRequest request
    ) {
        ComplaintResponse response = complaintService.verifyComplaint(id, request);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}/assign")
    public ResponseEntity<ComplaintResponse> assignComplaint(
            @PathVariable String id,
            @Valid @RequestBody AssignComplaintRequest request
    ) {
        ComplaintResponse response = complaintService.assignComplaint(id, request);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ComplaintResponse> updateComplaintStatus(
            @PathVariable String id,
            @Valid @RequestBody UpdateComplaintStatusRequest request
    ) {
        ComplaintResponse response = complaintService.updateComplaintStatus(id, request);
        return ResponseEntity.ok(response);
    }
}
