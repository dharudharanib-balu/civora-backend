package com.civora.backend.dto;

import com.civora.backend.entity.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthResponse {
    private Long id;
    private String fullName;
    private String email;
    private String mobile;
    private String address;
    private Role role;
    private LocalDateTime createdAt;
    private String message;
}
