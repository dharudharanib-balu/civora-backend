package com.civora.backend.controller;

import com.civora.backend.dto.AiClassifyRequest;
import com.civora.backend.dto.AiClassifyResponse;
import com.civora.backend.service.AiClassificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiClassificationService aiClassificationService;

    @PostMapping("/classify")
    public ResponseEntity<AiClassifyResponse> classifyComplaint(
            @Valid @RequestBody AiClassifyRequest request
    ) {
        AiClassifyResponse response = aiClassificationService.classify(request);
        return ResponseEntity.ok(response);
    }
}
