package com.rento.auth.config;

import com.rento.auth.domain.Role;
import com.rento.auth.domain.RoleCode;
import com.rento.auth.domain.User;
import com.rento.auth.domain.UserProfile;
import com.rento.auth.repo.RoleRepository;
import com.rento.auth.repo.UserProfileRepository;
import com.rento.auth.repo.UserRepository;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
public class AdminSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeedRunner.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserProfileRepository profileRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminName;
    private final String adminPassword;

    public AdminSeedRunner(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserProfileRepository profileRepository,
            PasswordEncoder passwordEncoder,
            @Value("${rento.seed.admin-email:}") String adminEmail,
            @Value("${rento.seed.admin-name:Rento Admin}") String adminName,
            @Value("${rento.seed.admin-password:}") String adminPassword) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.profileRepository = profileRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminName = adminName;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(adminEmail) || !StringUtils.hasText(adminPassword)) {
            return;
        }
        String email = adminEmail.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        Role userRole = roleRepository.findByCode(RoleCode.USER.name()).orElseThrow();
        Role adminRole = roleRepository.findByCode(RoleCode.ADMIN.name()).orElseThrow();
        User admin = userRepository.save(new User(email, passwordEncoder.encode(adminPassword),
                Set.of(userRole, adminRole)));
        profileRepository.save(new UserProfile(admin.getId(), adminName.trim()));
        log.info("Seeded initial ADMIN account");
    }
}
