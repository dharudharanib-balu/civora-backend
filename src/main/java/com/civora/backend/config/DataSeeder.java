package com.civora.backend.config;

import com.civora.backend.entity.Role;
import com.civora.backend.entity.User;
import com.civora.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private static final String DEFAULT_DEMO_PASSWORD = "Password123";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        String adminPassword = resolvePassword("DEMO_ADMIN_PASSWORD");
        String officerPassword = resolvePassword("DEMO_OFFICER_PASSWORD");

        seedUserIfMissing(
                "Vikram Rao",
                "admin@civora.demo",
                "9876500990",
                "Municipal Command Desk, Sector 4",
                adminPassword,
                Role.ADMIN
        );

        seedUserIfMissing(
                "Priya Nair",
                "officer@civora.demo",
                "9876500112",
                "Zone B Field Unit, Ward 12",
                officerPassword,
                Role.OFFICER
        );
    }

    private String resolvePassword(String envVarName) {
        String value = System.getenv(envVarName);
        return (value == null || value.isBlank()) ? DEFAULT_DEMO_PASSWORD : value;
    }

    private void seedUserIfMissing(
            String fullName,
            String email,
            String mobile,
            String address,
            String rawPassword,
            Role role
    ) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }

        User user = User.builder()
                .fullName(fullName)
                .email(email)
                .mobile(mobile)
                .address(address)
                .password(passwordEncoder.encode(rawPassword))
                .role(role)
                .build();

        userRepository.save(user);
        log.info("Seeded demo {} account: {}", role, email);
    }
}
