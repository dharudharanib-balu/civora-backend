package com.civora.backend.service;

import com.civora.backend.dto.AuthResponse;
import com.civora.backend.dto.LoginRequest;
import com.civora.backend.dto.RegisterRequest;
import com.civora.backend.entity.Role;
import com.civora.backend.entity.User;
import com.civora.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        authService = new AuthService(userRepository, passwordEncoder);
    }

    @Test
    void registerAlwaysAssignsCitizenAndHashesPassword() {
        RegisterRequest request = new RegisterRequest(
                "Aarav Mehta",
                "Citizen@Civora.Demo",
                "9876543210",
                "Password123",
                "Password123",
                "Ward 12, North Avenue"
        );

        when(userRepository.existsByEmailIgnoreCase("citizen@civora.demo")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(1L);
            u.setCreatedAt(LocalDateTime.now());
            return u;
        });

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();

        assertEquals(Role.CITIZEN, saved.getRole());
        assertEquals("citizen@civora.demo", saved.getEmail());
        assertNotEquals("Password123", saved.getPassword());
        assertTrue(passwordEncoder.matches("Password123", saved.getPassword()));
        assertEquals(Role.CITIZEN, response.getRole());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegisterRequest request = new RegisterRequest(
                "Aarav Mehta",
                "citizen@civora.demo",
                "9876543210",
                "Password123",
                "Password123",
                "Ward 12"
        );

        when(userRepository.existsByEmailIgnoreCase("citizen@civora.demo")).thenReturn(true);

        AuthException ex = assertThrows(AuthException.class, () -> authService.register(request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void loginRejectsRoleMismatch() {
        User adminUser = User.builder()
                .id(1L)
                .fullName("Vikram Rao")
                .email("admin@civora.demo")
                .mobile("9876500990")
                .address("Command Desk")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.ADMIN)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmailIgnoreCase("admin@civora.demo"))
                .thenReturn(Optional.of(adminUser));

        LoginRequest request = new LoginRequest("admin@civora.demo", "Password123", "CITIZEN");

        AuthException ex = assertThrows(AuthException.class, () -> authService.login(request));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void loginSucceedsWhenCredentialsAndRoleMatch() {
        User officerUser = User.builder()
                .id(2L)
                .fullName("Priya Nair")
                .email("officer@civora.demo")
                .mobile("9876500112")
                .address("Ward 12")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.OFFICER)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmailIgnoreCase("officer@civora.demo"))
                .thenReturn(Optional.of(officerUser));

        LoginRequest request = new LoginRequest("officer@civora.demo", "Password123", "Officer");
        AuthResponse response = authService.login(request);

        assertEquals(Role.OFFICER, response.getRole());
        assertEquals("officer@civora.demo", response.getEmail());
    }
}
