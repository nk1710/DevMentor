package com.example.demo.service;

import com.example.demo.common.ApiException;
import com.example.demo.common.InputRules;
import com.example.demo.dto.MentorPublicDto;
import com.example.demo.dto.ProfileRequests;
import com.example.demo.entity.Mentor;
import com.example.demo.repository.*;
import com.example.demo.security.AuthPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MentorService {

    private final MentorRepository mentors;
    private final SlotRepository slots;
    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final CollegeSessionRepository collegeSessions;
    private final EmailService email;

    public MentorService(MentorRepository mentors, SlotRepository slots, BookingRepository bookings,
                         PaymentRepository payments, CollegeSessionRepository collegeSessions, EmailService email) {
        this.mentors = mentors;
        this.slots = slots;
        this.bookings = bookings;
        this.payments = payments;
        this.collegeSessions = collegeSessions;
        this.email = email;
    }

    public static boolean isOwnerOrAdmin(AuthPrincipal me, Long mentorId) {
        return me != null && (me.isAdmin() || me.is(AuthPrincipal.MENTOR, mentorId));
    }

    @Transactional(readOnly = true)
    public List<MentorPublicDto> publicList(String skill) {
        List<Mentor> list = (skill == null || skill.isBlank())
                ? mentors.findPublic()
                : mentors.findPublicBySkill(skill.trim().length() > 100 ? skill.trim().substring(0, 100) : skill.trim());
        return list.stream().map(MentorPublicDto::of).toList();
    }

    @Transactional(readOnly = true)
    public List<Mentor> adminList() {
        return mentors.findAll();
    }

    /** Owner and admin get the full profile; everyone else gets the public view of approved mentors. */
    @Transactional(readOnly = true)
    public Object get(AuthPrincipal me, Long id) {
        Mentor m = mentors.findById(id).orElseThrow(() -> ApiException.notFound("Mentor not found"));
        if (isOwnerOrAdmin(me, id)) return m;
        if (!m.isApprovedMentor()) throw ApiException.notFound("Mentor not found");
        return MentorPublicDto.of(m);
    }

    @Transactional
    public Mentor updateProfile(AuthPrincipal me, Long id, ProfileRequests.Mentor req) {
        if (!isOwnerOrAdmin(me, id)) throw ApiException.forbidden();
        if (req == null) throw ApiException.badRequest("Request body is required");
        Mentor m = mentors.findById(id).orElseThrow(() -> ApiException.notFound("Mentor not found"));
        if (req.name() != null) m.setName(InputRules.requiredText(req.name(), 100, "Name"));
        if (req.bio() != null) m.setBio(InputRules.text(req.bio(), 2000, "Bio"));
        if (req.skills() != null) m.setSkills(InputRules.requiredText(req.skills(), 2000, "Skills"));
        if (req.location() != null) m.setLocation(InputRules.text(req.location(), 255, "Location"));
        if (req.phone() != null) m.setPhone(InputRules.phone(req.phone()));
        if (req.linkedinUrl() != null) m.setLinkedinUrl(InputRules.url(req.linkedinUrl(), "LinkedIn URL"));
        if (req.githubUrl() != null) m.setGithubUrl(InputRules.url(req.githubUrl(), "GitHub URL"));
        if (req.resumeUrl() != null) m.setResumeUrl(InputRules.resumeUrl(req.resumeUrl()));
        if (req.designation() != null) m.setDesignation(InputRules.text(req.designation(), 100, "Designation"));
        if (req.experience() != null) m.setExperience(InputRules.text(req.experience(), 100, "Experience"));
        if (req.pricePerHour() != null) m.setPricePerHour(InputRules.price(req.pricePerHour()));
        if (req.isAvailable() != null) m.setIsAvailable(req.isAvailable());
        return m;
    }

    @Transactional
    public Mentor setApproval(Long id, boolean approved) {
        Mentor m = mentors.findById(id).orElseThrow(() -> ApiException.notFound("Mentor not found"));
        boolean wasApproved = Boolean.TRUE.equals(m.getApproved());
        m.setApproved(approved);
        if (approved && !wasApproved) {
            email.send(m.getEmail(), "Your DevMentor mentor profile is approved",
                "Hi " + m.getName() + ",\n\nYour mentor profile is now live. Add time slots from your dashboard so students can book you.");
        }
        return m;
    }

    /**
     * Mentors with history (bookings, payments, college sessions) are deactivated instead of
     * deleted, so financial records stay intact.
     * @return "DELETED" or "DEACTIVATED"
     */
    @Transactional
    public String delete(Long id) {
        Mentor m = mentors.findById(id).orElseThrow(() -> ApiException.notFound("Mentor not found"));
        if (bookings.existsByMentorId(id) || payments.existsByMentorId(id) || collegeSessions.existsByMentorId(id)) {
            m.setApproved(false);
            m.setIsAvailable(false);
            return "DEACTIVATED";
        }
        slots.deleteAll(slots.findByMentor_IdOrderByDateAscStartTimeAsc(id));
        mentors.delete(m);
        return "DELETED";
    }
}
