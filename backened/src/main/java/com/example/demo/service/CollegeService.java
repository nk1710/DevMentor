package com.example.demo.service;

import com.example.demo.common.ApiException;
import com.example.demo.common.InputRules;
import com.example.demo.common.TimeService;
import com.example.demo.dto.CollegeSessionRequest;
import com.example.demo.dto.ProfileRequests;
import com.example.demo.entity.*;
import com.example.demo.repository.*;
import com.example.demo.security.AuthPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class CollegeService {

    /** Plan limits: sessions per calendar month and max students per session. */
    public record PlanLimits(int sessionsPerMonth, int maxStudents) {}

    public static final Map<String, PlanLimits> PLANS = Map.of(
            "BASIC", new PlanLimits(2, 50),
            "PRO", new PlanLimits(4, 200),
            "ENTERPRISE", new PlanLimits(Integer.MAX_VALUE, 1000));

    private static final Set<String> ALL_PLANS = Set.of("NONE", "BASIC", "PRO", "ENTERPRISE");
    private static final Set<String> SESSION_STATUSES = Set.of(
            CollegeSession.PENDING, CollegeSession.CONFIRMED, CollegeSession.COMPLETED, CollegeSession.CANCELLED);

    private final CollegeRepository colleges;
    private final CollegeSessionRepository sessions;
    private final MentorRepository mentors;
    private final SlotRepository slots;
    private final TimeService time;
    private final EmailService email;

    public CollegeService(CollegeRepository colleges, CollegeSessionRepository sessions, MentorRepository mentors,
                          SlotRepository slots, TimeService time, EmailService email) {
        this.colleges = colleges;
        this.sessions = sessions;
        this.mentors = mentors;
        this.slots = slots;
        this.time = time;
        this.email = email;
    }

    private static boolean isOwnerOrAdmin(AuthPrincipal me, Long collegeId) {
        return me != null && (me.isAdmin() || me.is(AuthPrincipal.COLLEGE, collegeId));
    }

    public boolean planActive(College c) {
        if (c.getPlan() == null || !PLANS.containsKey(c.getPlan())) return false;
        if (Boolean.FALSE.equals(c.getIsActive())) return false;
        if (c.getSubscriptionExpiry() == null) return false;
        try {
            return !LocalDate.parse(c.getSubscriptionExpiry()).isBefore(time.today());
        } catch (Exception e) {
            return false;
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> get(AuthPrincipal me, Long id) {
        if (!isOwnerOrAdmin(me, id)) throw ApiException.forbidden();
        College c = colleges.findById(id).orElseThrow(() -> ApiException.notFound("College not found"));
        return view(c);
    }

    private Map<String, Object> view(College c) {
        var m = new java.util.LinkedHashMap<String, Object>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("email", c.getEmail());
        if (c.getPhone() != null) m.put("phone", c.getPhone());
        if (c.getAddress() != null) m.put("address", c.getAddress());
        if (c.getCity() != null) m.put("city", c.getCity());
        if (c.getContactPerson() != null) m.put("contactPerson", c.getContactPerson());
        m.put("plan", c.getPlan() == null ? "NONE" : c.getPlan());
        if (c.getSubscriptionExpiry() != null) m.put("subscriptionExpiry", c.getSubscriptionExpiry());
        m.put("planActive", planActive(c));
        PlanLimits l = PLANS.get(c.getPlan());
        if (l != null) {
            m.put("sessionsPerMonth", l.sessionsPerMonth() == Integer.MAX_VALUE ? null : l.sessionsPerMonth());
            m.put("maxStudents", l.maxStudents());
        }
        return m;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> all() {
        return colleges.findAll().stream().map(this::view).toList();
    }

    @Transactional
    public Map<String, Object> updateProfile(AuthPrincipal me, Long id, ProfileRequests.College req) {
        if (!isOwnerOrAdmin(me, id)) throw ApiException.forbidden();
        if (req == null) throw ApiException.badRequest("Request body is required");
        College c = colleges.findById(id).orElseThrow(() -> ApiException.notFound("College not found"));
        if (req.name() != null) c.setName(InputRules.requiredText(req.name(), 200, "College name"));
        if (req.phone() != null) c.setPhone(InputRules.phone(req.phone()));
        if (req.address() != null) c.setAddress(InputRules.text(req.address(), 500, "Address"));
        if (req.city() != null) c.setCity(InputRules.text(req.city(), 100, "City"));
        if (req.contactPerson() != null) c.setContactPerson(InputRules.text(req.contactPerson(), 100, "Contact person"));
        return view(c);
    }

    /** Admin activates a plan after the college has paid (invoice / bank transfer). */
    @Transactional
    public Map<String, Object> setPlan(Long id, String plan, String expiry) {
        String p = plan == null ? "" : plan.trim().toUpperCase();
        if (!ALL_PLANS.contains(p)) throw ApiException.badRequest("Plan must be one of NONE, BASIC, PRO, ENTERPRISE");
        College c = colleges.findById(id).orElseThrow(() -> ApiException.notFound("College not found"));
        if ("NONE".equals(p)) {
            c.setPlan("NONE");
            c.setSubscriptionExpiry(null);
        } else {
            LocalDate exp = TimeService.parseDate(expiry);
            if (exp.isBefore(time.today())) throw ApiException.badRequest("Expiry date must not be in the past");
            c.setPlan(p);
            c.setSubscriptionExpiry(exp.toString());
            c.setIsActive(true);
            email.send(c.getEmail(), "Your DevMentor " + p + " plan is active",
                    "Hi " + c.getName() + ",\n\nYour " + p + " plan is active until " + exp + ". You can now book live sessions from your dashboard.");
        }
        return view(c);
    }

    @Transactional
    public void delete(Long id) {
        College c = colleges.findById(id).orElseThrow(() -> ApiException.notFound("College not found"));
        if (sessions.existsByCollegeId(id)) {
            throw ApiException.conflict("This college has sessions on record and cannot be deleted. Set its plan to NONE instead.");
        }
        colleges.delete(c);
    }

    // ------------------------------------------------------------------ sessions

    private static LocalDateTime start(CollegeSession s) {
        return TimeService.at(s.getScheduledDate(), s.getScheduledTime());
    }

    private static LocalDateTime end(CollegeSession s) {
        return start(s).plusMinutes(s.getDurationMinutes() == null ? 60 : s.getDurationMinutes());
    }

    public static LocalDateTime[] window(CollegeSession s) {
        return new LocalDateTime[]{start(s), end(s)};
    }

    @Transactional
    public CollegeSession book(AuthPrincipal me, Long collegeId, Long mentorId, CollegeSessionRequest req) {
        if (!me.is(AuthPrincipal.COLLEGE, collegeId)) throw ApiException.forbidden();
        if (req == null) throw ApiException.badRequest("Request body is required");
        College college = colleges.findById(collegeId).orElseThrow(() -> ApiException.notFound("College not found"));
        if (!planActive(college)) {
            throw ApiException.conflict("Your college does not have an active plan. Please contact us to activate one.");
        }
        PlanLimits limits = PLANS.get(college.getPlan());

        Mentor mentor = mentors.findById(mentorId).orElseThrow(() -> ApiException.notFound("Mentor not found"));
        if (!mentor.isApprovedMentor() || Boolean.FALSE.equals(mentor.getIsAvailable())) {
            throw ApiException.conflict("This mentor is not accepting sessions right now");
        }

        String topic = InputRules.requiredText(req.topic(), 200, "Topic");
        LocalDate date = TimeService.parseDate(req.scheduledDate());
        LocalTime st = TimeService.parseTime(req.scheduledTime());
        LocalDateTime start = LocalDateTime.of(date, st);
        if (start.isBefore(time.now().plusHours(24))) {
            throw ApiException.badRequest("Sessions must be booked at least 24 hours in advance");
        }
        if (date.isAfter(time.today().plusDays(180))) throw ApiException.badRequest("Sessions can be booked at most 180 days ahead");
        int duration = req.durationMinutes() == null ? 60 : req.durationMinutes();
        if (duration < 30 || duration > 240) throw ApiException.badRequest("Duration must be between 30 and 240 minutes");
        int max = req.maxStudents() == null ? Math.min(50, limits.maxStudents()) : req.maxStudents();
        if (max < 1) throw ApiException.badRequest("Max students must be at least 1");
        if (max > limits.maxStudents()) {
            throw ApiException.badRequest("Your " + college.getPlan() + " plan allows up to " + limits.maxStudents() + " students per session");
        }
        String ym = date.toString().substring(0, 7);
        if (sessions.countActiveInMonth(collegeId, ym) >= limits.sessionsPerMonth()) {
            throw ApiException.conflict("Your " + college.getPlan() + " plan allows " + limits.sessionsPerMonth()
                    + " sessions per month. Upgrade your plan to book more.");
        }

        LocalDateTime end = start.plusMinutes(duration);
        for (CollegeSession other : sessions.findByMentorId(mentorId)) {
            if (CollegeSession.CANCELLED.equals(other.getStatus()) || CollegeSession.COMPLETED.equals(other.getStatus())) continue;
            if (start.isBefore(end(other)) && start(other).isBefore(end)) {
                throw ApiException.conflict("The mentor already has a session at that time");
            }
        }
        for (Slot s : slots.findByMentor_IdAndDate(mentorId, date.toString())) {
            if (s.isBooked() && start.isBefore(SlotService.end(s)) && SlotService.start(s).isBefore(end)) {
                throw ApiException.conflict("The mentor already has a session at that time");
            }
        }

        CollegeSession s = new CollegeSession();
        s.setCollege(college);
        s.setMentor(mentor);
        s.setTopic(topic);
        s.setScheduledDate(date.toString());
        s.setScheduledTime(st.toString());
        s.setDurationMinutes(duration);
        s.setSessionType(InputRules.text(req.sessionType(), 50, "Session type"));
        s.setMaxStudents(max);
        s.setStatus(CollegeSession.PENDING);
        s.setRoomId(PaymentService.newRoomId("cs-"));
        s = sessions.save(s);

        email.send(mentor.getEmail(), "New college session request: " + topic,
                "Hi " + mentor.getName() + ",\n\n" + college.getName() + " requested a live session \"" + topic + "\" on "
                + date + " at " + st + " (" + duration + " min). Please confirm or decline it from your dashboard.");
        return s;
    }

    @Transactional(readOnly = true)
    public List<CollegeSession> forCollege(AuthPrincipal me, Long collegeId) {
        if (!isOwnerOrAdmin(me, collegeId)) throw ApiException.forbidden();
        return sessions.findByCollegeIdOrderByIdDesc(collegeId);
    }

    @Transactional(readOnly = true)
    public List<CollegeSession> forMentor(AuthPrincipal me, Long mentorId) {
        if (!MentorService.isOwnerOrAdmin(me, mentorId)) throw ApiException.forbidden();
        return sessions.findByMentorIdOrderByIdDesc(mentorId);
    }

    @Transactional(readOnly = true)
    public List<CollegeSession> allSessions() {
        return sessions.findAllWithDetails();
    }

    private CollegeSession load(Long id) {
        return sessions.findByIdWithDetails(id).orElseThrow(() -> ApiException.notFound("Session not found"));
    }

    @Transactional
    public CollegeSession adminSetStatus(Long id, String status) {
        String st = status == null ? "" : status.trim().toUpperCase();
        if (!SESSION_STATUSES.contains(st)) throw ApiException.badRequest("Invalid status");
        CollegeSession s = load(id);
        s.setStatus(st);
        return s;
    }

    /** The assigned mentor (or admin) accepts a pending request. */
    @Transactional
    public CollegeSession confirm(AuthPrincipal me, Long id) {
        CollegeSession s = load(id);
        if (!MentorService.isOwnerOrAdmin(me, s.getMentor().getId())) throw ApiException.forbidden();
        if (!CollegeSession.PENDING.equals(s.getStatus())) throw ApiException.conflict("Only pending sessions can be confirmed");
        if (!start(s).isAfter(time.now())) throw ApiException.conflict("This session's start time has passed");
        s.setStatus(CollegeSession.CONFIRMED);
        email.send(s.getCollege().getEmail(), "Session confirmed: " + s.getTopic(),
                "Hi " + s.getCollege().getName() + ",\n\n" + s.getMentor().getName() + " confirmed \"" + s.getTopic() + "\" on "
                + s.getScheduledDate() + " at " + s.getScheduledTime() + ". Join from your dashboard up to 15 minutes before.");
        return s;
    }

    /** Mentor declines, or the college / admin cancels, before the session starts. */
    @Transactional
    public CollegeSession cancel(AuthPrincipal me, Long id) {
        CollegeSession s = load(id);
        boolean mentor = MentorService.isOwnerOrAdmin(me, s.getMentor().getId());
        boolean college = isOwnerOrAdmin(me, s.getCollege().getId());
        if (!mentor && !college) throw ApiException.forbidden();
        if (!CollegeSession.PENDING.equals(s.getStatus()) && !CollegeSession.CONFIRMED.equals(s.getStatus())) {
            throw ApiException.conflict("This session can no longer be cancelled");
        }
        if (!me.isAdmin() && !start(s).isAfter(time.now())) throw ApiException.conflict("This session has already started");
        s.setStatus(CollegeSession.CANCELLED);
        String to = me.isCollege() ? s.getMentor().getEmail() : s.getCollege().getEmail();
        email.send(to, "Session cancelled: " + s.getTopic(),
                "The session \"" + s.getTopic() + "\" on " + s.getScheduledDate() + " at " + s.getScheduledTime() + " has been cancelled.");
        return s;
    }

    @Transactional
    public CollegeSession complete(AuthPrincipal me, Long id) {
        CollegeSession s = load(id);
        if (!MentorService.isOwnerOrAdmin(me, s.getMentor().getId())) throw ApiException.forbidden();
        if (!CollegeSession.CONFIRMED.equals(s.getStatus())) throw ApiException.conflict("Only confirmed sessions can be completed");
        if (start(s).isAfter(time.now())) throw ApiException.conflict("A session can be completed only after it starts");
        s.setStatus(CollegeSession.COMPLETED);
        return s;
    }

    /** The college (or admin) shares questions for the mentor ahead of the session. */
    @Transactional
    public CollegeSession setQuestions(AuthPrincipal me, Long id, String questions) {
        CollegeSession s = load(id);
        if (!isOwnerOrAdmin(me, s.getCollege().getId())) throw ApiException.forbidden();
        if (CollegeSession.CANCELLED.equals(s.getStatus()) || CollegeSession.COMPLETED.equals(s.getStatus())) {
            throw ApiException.conflict("Questions cannot be changed for a finished or cancelled session");
        }
        s.setQuestions(InputRules.requiredText(questions, 2000, "Questions"));
        return s;
    }
}
