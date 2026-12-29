package com.rento.config;

import com.rento.user.User;
import com.rento.user.UserRepository;
import com.rento.user.UserRole;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AdminSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeedRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminName;
    private final String adminEmail;
    private final String adminPassword;

    public AdminSeedRunner(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${rento.admin-seed.name:}") String adminName,
            @Value("${rento.admin-seed.email:}") String adminEmail,
            @Value("${rento.admin-seed.password:}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminName = adminName;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(adminEmail) || !StringUtils.hasText(adminPassword)) {
            log.info("Admin seed skipped: ADMIN_EMAIL or ADMIN_PASSWORD not configured");
            return;
        }
        String normalizedEmail = adminEmail.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            log.info("Admin seed skipped: account already exists for configured email");
            return;
        }
        String name = StringUtils.hasText(adminName) ? adminName.trim() : "Admin";
        User admin = new User(name, normalizedEmail, passwordEncoder.encode(adminPassword), UserRole.ADMIN);
        userRepository.save(admin);
        log.info("Seeded initial ADMIN account");
    }
}
