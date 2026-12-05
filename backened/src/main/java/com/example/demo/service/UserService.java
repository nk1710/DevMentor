package com.example.demo.service;

import com.example.demo.common.ApiException;
import com.example.demo.common.InputRules;
import com.example.demo.dto.ProfileRequests;
import com.example.demo.entity.User;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.PaymentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.AuthPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository users;
    private final BookingRepository bookings;
    private final PaymentRepository payments;

    public UserService(UserRepository users, BookingRepository bookings, PaymentRepository payments) {
        this.users = users;
        this.bookings = bookings;
        this.payments = payments;
    }

    /** Students and admins both live in the users table. */
    private static boolean canAccess(AuthPrincipal me, Long userId) {
        if (me == null) return false;
        if (me.isAdmin()) return true;
        return me.isUser() && me.id().equals(userId);
    }

    @Transactional(readOnly = true)
    public User get(AuthPrincipal me, Long id) {
        if (!canAccess(me, id)) throw ApiException.forbidden();
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
    }

    @Transactional(readOnly = true)
    public List<User> all() {
        return users.findAll();
    }

    @Transactional
    public User updateProfile(AuthPrincipal me, Long id, ProfileRequests.User req) {
        if (!canAccess(me, id)) throw ApiException.forbidden();
        if (req == null) throw ApiException.badRequest("Request body is required");
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
        if (req.name() != null) u.setName(InputRules.requiredText(req.name(), 100, "Name"));
        if (req.bio() != null) u.setBio(InputRules.text(req.bio(), 2000, "Bio"));
        if (req.skills() != null) u.setSkills(InputRules.text(req.skills(), 2000, "Skills"));
        if (req.location() != null) u.setLocation(InputRules.text(req.location(), 255, "Location"));
        if (req.phone() != null) u.setPhone(InputRules.phone(req.phone()));
        if (req.linkedinUrl() != null) u.setLinkedinUrl(InputRules.url(req.linkedinUrl(), "LinkedIn URL"));
        if (req.githubUrl() != null) u.setGithubUrl(InputRules.url(req.githubUrl(), "GitHub URL"));
        if (req.resumeUrl() != null) u.setResumeUrl(InputRules.resumeUrl(req.resumeUrl()));
        return u;
    }

    @Transactional
    public void delete(AuthPrincipal me, Long id) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
        if (AuthPrincipal.ADMIN.equals(u.getRole())) {
            throw ApiException.badRequest("Admin accounts cannot be deleted from the dashboard");
        }
        if (bookings.existsByUserId(id) || payments.existsByUserId(id)) {
            throw ApiException.conflict(
                "This user has bookings or payments. Records must be kept for accounting, so the user cannot be deleted.");
        }
        users.delete(u);
    }
}
