package com.civora.backend.service;

import com.civora.backend.dto.AuthResponse;
import com.civora.backend.dto.LoginRequest;
import com.civora.backend.dto.RegisterRequest;
import com.civora.backend.entity.Role;
import com.civora.backend.entity.User;
import com.civora.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);

        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "Password and confirm password do not match."
            );
        }

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new AuthException(
                    HttpStatus.CONFLICT,
                    "An account with this email already exists."
            );
        }

        User user = User.builder()
                .fullName(request.getFullName().trim())
                .email(normalizedEmail)
                .mobile(request.getMobile().trim())
                .password(passwordEncoder.encode(request.getPassword()))
                .address(request.getAddress().trim())
                .role(Role.CITIZEN)
                .build();

        User saved = userRepository.save(user);
        return toAuthResponse(saved, "Citizen registration successful.");
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        Role selectedRole = parseRole(request.getRole());
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new AuthException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid email or password."
                ));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new AuthException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password."
            );
        }

        if (user.getRole() != selectedRole) {
            throw new AuthException(
                    HttpStatus.FORBIDDEN,
                    "Role mismatch: this account is registered as " + user.getRole()
                            + ", not " + selectedRole + "."
            );
        }

        return toAuthResponse(user, "Login successful.");
    }

    private Role parseRole(String rawRole) {
        if (rawRole == null || rawRole.trim().isEmpty()) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "Role is required. Allowed roles: CITIZEN, ADMIN, OFFICER."
            );
        }

        try {
            return Role.valueOf(rawRole.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid role '" + rawRole + "'. Allowed roles: CITIZEN, ADMIN, OFFICER."
            );
        }
    }

    private AuthResponse toAuthResponse(User user, String message) {
        return AuthResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .mobile(user.getMobile())
                .address(user.getAddress())
                .role(user.getRole())
                .createdAt(user.getCreatedAt())
                .message(message)
                .build();
    }
}
