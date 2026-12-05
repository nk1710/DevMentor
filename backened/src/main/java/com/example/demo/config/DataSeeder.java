package com.example.demo.config;

import com.example.demo.entity.Mentor;
import com.example.demo.entity.User;
import com.example.demo.repository.MentorRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.common.InputRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first admin from ADMIN_EMAIL / ADMIN_PASSWORD (only if that account does not exist yet).
 * Demo accounts are created only when SEED_DEMO_DATA=true (never in production).
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository users;
    private final MentorRepository mentors;
    private final PasswordEncoder encoder;
    private final String adminEmail;
    private final String adminPassword;
    private final boolean demoData;

    public DataSeeder(UserRepository users, MentorRepository mentors, PasswordEncoder encoder,
                      @Value("${app.seed.admin-email:}") String adminEmail,
                      @Value("${app.seed.admin-password:}") String adminPassword,
                      @Value("${app.seed.demo-data:false}") boolean demoData) {
        this.users = users;
        this.mentors = mentors;
        this.encoder = encoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.demoData = demoData;
    }

    @Override
    public void run(String... args) {
        seedAdmin();
        if (demoData) seedDemo();
    }

    private void seedAdmin() {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            log.info("ADMIN_EMAIL/ADMIN_PASSWORD not set: no admin account seeded");
            return;
        }
        String email = InputRules.email(adminEmail);
        if (users.existsByEmailIgnoreCase(email) || mentors.existsByEmailIgnoreCase(email)) return;
        InputRules.password(adminPassword);
        User admin = new User();
        admin.setName("Admin");
        admin.setEmail(email);
        admin.setPassword(encoder.encode(adminPassword));
        admin.setRole("ADMIN");
        admin.setEmailVerified(true);
        users.save(admin);
        log.info("Admin account created for {}", email);
    }

    private void seedDemo() {
        log.warn("SEED_DEMO_DATA=true: creating demo accounts. Never enable this in production.");
        if (!users.existsByEmailIgnoreCase("user@test.com")) {
            User u = new User();
            u.setName("Test User");
            u.setEmail("user@test.com");
            u.setPassword(encoder.encode("password123"));
            u.setRole("USER");
            u.setEmailVerified(true);
            users.save(u);
        }
        if (!mentors.existsByEmailIgnoreCase("mentor@test.com")) {
            Mentor m = new Mentor();
            m.setName("Test Mentor");
            m.setEmail("mentor@test.com");
            m.setPassword(encoder.encode("password123"));
            m.setSkills("Java, Spring Boot, React");
            m.setExperience("5 years");
            m.setDesignation("Senior Developer");
            m.setBio("Demo mentor account");
            m.setPricePerHour(500.0);
            m.setIsAvailable(true);
            m.setApproved(true);
            m.setEmailVerified(true);
            m.setTotalSessions(0);
            mentors.save(m);
        }
    }
}
