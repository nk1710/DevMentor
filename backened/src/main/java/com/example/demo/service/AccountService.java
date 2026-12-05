package com.example.demo.service;

import com.example.demo.common.ApiException;
import com.example.demo.common.InputRules;
import com.example.demo.dto.LoginResponse;
import com.example.demo.dto.RegisterRequests;
import com.example.demo.entity.AccountToken;
import com.example.demo.entity.College;
import com.example.demo.entity.Mentor;
import com.example.demo.entity.User;
import com.example.demo.repository.AccountTokenRepository;
import com.example.demo.repository.CollegeRepository;
import com.example.demo.repository.MentorRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.AuthPrincipal;
import com.example.demo.security.JwtUtil;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/** Registration, login, email verification and password reset for all account types. */
@Service
public class AccountService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final MentorRepository mentors;
    private final CollegeRepository colleges;
    private final AccountTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final JwtUtil jwtUtil;
    private final EmailService email;
    private final LoginAttemptService attempts;
    /** Used to keep login timing equal whether or not the account exists. */
    private final String dummyHash;

    public AccountService(UserRepository users, MentorRepository mentors, CollegeRepository colleges,
                          AccountTokenRepository tokens, PasswordEncoder encoder, JwtUtil jwtUtil,
                          EmailService email, LoginAttemptService attempts) {
        this.users = users;
        this.mentors = mentors;
        this.colleges = colleges;
        this.tokens = tokens;
        this.encoder = encoder;
        this.jwtUtil = jwtUtil;
        this.email = email;
        this.attempts = attempts;
        this.dummyHash = encoder.encode("dummy-password-for-timing-1");
    }

    // ---------------------------------------------------------------- registration

    /** An email can belong to only one account of any type; tokens and ownership rely on it. */
    public void ensureEmailFree(String normalizedEmail) {
        if (users.existsByEmailIgnoreCase(normalizedEmail)
                || mentors.existsByEmailIgnoreCase(normalizedEmail)
                || colleges.existsByEmailIgnoreCase(normalizedEmail)) {
            throw ApiException.conflict("An account with this email already exists");
        }
    }

    private boolean verificationRequired() { return email.isEnabled(); }

    @Transactional
    public User registerUser(RegisterRequests.User req) {
        if (req == null) throw ApiException.badRequest("Request body is required");
        String mail = InputRules.email(req.email());
        InputRules.password(req.password());
        ensureEmailFree(mail);

        User u = new User();
        u.setName(InputRules.requiredText(req.name(), 100, "Name"));
        u.setEmail(mail);
        u.setPassword(encoder.encode(req.password()));
        u.setRole(AuthPrincipal.USER);
        u.setEmailVerified(!verificationRequired());
        u = users.save(u);
        sendVerification(AuthPrincipal.USER, u.getId(), u.getEmail(), u.isVerified());
        return u;
    }

    @Transactional
    public Mentor registerMentor(RegisterRequests.Mentor req) {
        if (req == null) throw ApiException.badRequest("Request body is required");
        String mail = InputRules.email(req.email());
        InputRules.password(req.password());
        ensureEmailFree(mail);

        Mentor m = new Mentor();
        m.setName(InputRules.requiredText(req.name(), 100, "Name"));
        m.setEmail(mail);
        m.setPassword(encoder.encode(req.password()));
        m.setSkills(InputRules.requiredText(req.skills(), 2000, "Skills"));
        m.setExperience(InputRules.text(req.experience(), 100, "Experience"));
        m.setDesignation(InputRules.text(req.designation(), 100, "Designation"));
        if (req.pricePerHour() == null) throw ApiException.badRequest("Price per hour is required");
        m.setPricePerHour(InputRules.price(req.pricePerHour()));
        m.setRole(AuthPrincipal.MENTOR);
        m.setTotalSessions(0);
        m.setIsAvailable(true);
        m.setApproved(false); // hidden until an admin reviews the profile
        m.setEmailVerified(!verificationRequired());
        m = mentors.save(m);
        sendVerification(AuthPrincipal.MENTOR, m.getId(), m.getEmail(), m.isVerified());
        return m;
    }

    @Transactional
    public College registerCollege(RegisterRequests.College req) {
        if (req == null) throw ApiException.badRequest("Request body is required");
        String mail = InputRules.email(req.email());
        InputRules.password(req.password());
        ensureEmailFree(mail);

        College c = new College();
        c.setName(InputRules.requiredText(req.name(), 200, "College name"));
        c.setEmail(mail);
        c.setPassword(encoder.encode(req.password()));
        c.setPhone(InputRules.phone(req.phone()));
        c.setCity(InputRules.text(req.city(), 100, "City"));
        c.setAddress(InputRules.text(req.address(), 500, "Address"));
        c.setContactPerson(InputRules.text(req.contactPerson(), 100, "Contact person"));
        c.setPlan("NONE"); // activated by admin after the plan is paid for
        c.setIsActive(true);
        c.setEmailVerified(!verificationRequired());
        c = colleges.save(c);
        sendVerification(AuthPrincipal.COLLEGE, c.getId(), c.getEmail(), c.isVerified());
        return c;
    }

    // ---------------------------------------------------------------- login

    private record Account(Long id, String name, String email, String passwordHash, String role, boolean verified) {}

    private Account find(String type, String mail) {
        switch (type) {
            case AuthPrincipal.USER -> {
                User u = users.findFirstByEmailIgnoreCase(mail);
                return u == null ? null : new Account(u.getId(), u.getName(), u.getEmail(), u.getPassword(),
                        u.getRole() == null ? AuthPrincipal.USER : u.getRole(), u.isVerified());
            }
            case AuthPrincipal.MENTOR -> {
                Mentor m = mentors.findFirstByEmailIgnoreCase(mail);
                return m == null ? null : new Account(m.getId(), m.getName(), m.getEmail(), m.getPassword(),
                        AuthPrincipal.MENTOR, m.isVerified());
            }
            case AuthPrincipal.COLLEGE -> {
                College c = colleges.findFirstByEmailIgnoreCase(mail);
                return c == null ? null : new Account(c.getId(), c.getName(), c.getEmail(), c.getPassword(),
                        AuthPrincipal.COLLEGE, c.isVerified());
            }
            default -> throw ApiException.badRequest("Invalid account type");
        }
    }

    /** type is USER (also used by admins), MENTOR or COLLEGE. */
    public LoginResponse login(String type, String rawEmail, String password) {
        String mail = rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
        long locked = attempts.lockedForSeconds(type, mail);
        if (locked > 0) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many failed attempts. Try again in " + ((locked + 59) / 60) + " minutes.");
        }
        Account a = find(type, mail);
        boolean ok = encoder.matches(password, a == null || a.passwordHash() == null ? dummyHash : a.passwordHash());
        if (a == null || !ok) {
            attempts.failed(type, mail);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        attempts.succeeded(type, mail);
        if (!a.verified()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Please verify your email first. Check your inbox for the verification link.");
        }
        String token = jwtUtil.generateToken(a.id(), a.email(), a.role());
        return new LoginResponse(a.id(), a.name(), a.email(), a.role(), token, jwtUtil.getExpirationMs());
    }

    // ---------------------------------------------------------------- tokens

    private static String hash(String token) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String issueToken(String type, Long id, String purpose, long validMinutes) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        AccountToken t = new AccountToken();
        t.setTokenHash(hash(raw));
        t.setAccountType(type);
        t.setAccountId(id);
        t.setPurpose(purpose);
        t.setExpiresAt(LocalDateTime.now().plusMinutes(validMinutes));
        tokens.save(t);
        return raw;
    }

    private AccountToken consume(String raw, String purpose) {
        if (raw == null || raw.isBlank()) throw ApiException.badRequest("Invalid or expired link");
        AccountToken t = tokens.findByTokenHash(hash(raw.trim()))
                .filter(x -> purpose.equals(x.getPurpose()))
                .filter(x -> x.getUsedAt() == null)
                .filter(x -> x.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> ApiException.badRequest("Invalid or expired link"));
        t.setUsedAt(LocalDateTime.now());
        return t;
    }

    private void sendVerification(String type, Long id, String mail, boolean alreadyVerified) {
        if (alreadyVerified) return;
        String raw = issueToken(type, id, AccountToken.EMAIL_VERIFY, 48 * 60);
        email.sendLink(mail, "Verify your DevMentor email",
                "Welcome to DevMentor! Please confirm your email address by opening this link (valid for 48 hours):",
                "/verify-email", raw);
    }

    private static String normalizeType(String role) {
        String r = role == null ? AuthPrincipal.USER : role.trim().toUpperCase(Locale.ROOT);
        if (r.equals(AuthPrincipal.ADMIN)) r = AuthPrincipal.USER;
        if (!r.equals(AuthPrincipal.USER) && !r.equals(AuthPrincipal.MENTOR) && !r.equals(AuthPrincipal.COLLEGE)) {
            throw ApiException.badRequest("Invalid account type");
        }
        return r;
    }

    /** Always succeeds silently so the endpoint cannot be used to discover registered emails. */
    @Transactional
    public void requestPasswordReset(String rawEmail, String role) {
        String type = normalizeType(role);
        String mail = rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
        Account a = find(type, mail);
        if (a == null) return;
        String raw = issueToken(type, a.id(), AccountToken.PASSWORD_RESET, 60);
        email.sendLink(a.email(), "Reset your DevMentor password",
                "We received a request to reset your password. Open this link within 1 hour to choose a new one:",
                "/reset-password", raw);
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        InputRules.password(newPassword);
        AccountToken t = consume(rawToken, AccountToken.PASSWORD_RESET);
        String hashed = encoder.encode(newPassword);
        switch (t.getAccountType()) {
            case AuthPrincipal.USER -> users.findById(t.getAccountId()).ifPresent(u -> {
                u.setPassword(hashed);
                u.setEmailVerified(true); // they proved control of the inbox
                attempts.succeeded(AuthPrincipal.USER, u.getEmail());
            });
            case AuthPrincipal.MENTOR -> mentors.findById(t.getAccountId()).ifPresent(m -> {
                m.setPassword(hashed);
                m.setEmailVerified(true);
                attempts.succeeded(AuthPrincipal.MENTOR, m.getEmail());
            });
            case AuthPrincipal.COLLEGE -> colleges.findById(t.getAccountId()).ifPresent(c -> {
                c.setPassword(hashed);
                c.setEmailVerified(true);
                attempts.succeeded(AuthPrincipal.COLLEGE, c.getEmail());
            });
            default -> throw ApiException.badRequest("Invalid or expired link");
        }
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        AccountToken t = consume(rawToken, AccountToken.EMAIL_VERIFY);
        switch (t.getAccountType()) {
            case AuthPrincipal.USER -> users.findById(t.getAccountId()).ifPresent(u -> u.setEmailVerified(true));
            case AuthPrincipal.MENTOR -> mentors.findById(t.getAccountId()).ifPresent(m -> m.setEmailVerified(true));
            case AuthPrincipal.COLLEGE -> colleges.findById(t.getAccountId()).ifPresent(c -> c.setEmailVerified(true));
            default -> throw ApiException.badRequest("Invalid or expired link");
        }
    }

    @Transactional
    public void resendVerification(String rawEmail, String role) {
        String type = normalizeType(role);
        String mail = rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
        Account a = find(type, mail);
        if (a == null || a.verified()) return;
        sendVerification(type, a.id(), a.email(), false);
    }
}
