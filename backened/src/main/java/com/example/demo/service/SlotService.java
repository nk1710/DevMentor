package com.example.demo.service;

import com.example.demo.common.ApiException;
import com.example.demo.common.TimeService;
import com.example.demo.dto.SlotRequest;
import com.example.demo.entity.Mentor;
import com.example.demo.entity.Slot;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.MentorRepository;
import com.example.demo.repository.SlotRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
public class SlotService {

    public static final int MIN_MINUTES = 15;
    public static final int MAX_MINUTES = 240;
    public static final int MAX_DAYS_AHEAD = 180;

    private final SlotRepository slots;
    private final MentorRepository mentors;
    private final BookingRepository bookings;
    private final TimeService time;
    private final EntityManager em;

    public SlotService(SlotRepository slots, MentorRepository mentors, BookingRepository bookings,
                       TimeService time, EntityManager em) {
        this.slots = slots;
        this.mentors = mentors;
        this.bookings = bookings;
        this.time = time;
        this.em = em;
    }

    public static LocalDateTime start(Slot s) { return TimeService.at(s.getDate(), s.getStartTime()); }
    public static LocalDateTime end(Slot s) { return TimeService.at(s.getDate(), s.getEndTime()); }

    public static int durationMinutes(Slot s) {
        return (int) Duration.between(start(s), end(s)).toMinutes();
    }

    public boolean isHeldByOther(Slot s, Long userId) {
        return s.getHoldUserId() != null && s.getHoldExpiresAt() != null
                && s.getHoldExpiresAt().isAfter(time.now())
                && !s.getHoldUserId().equals(userId);
    }

    /** Throws a user-facing error if this slot cannot be bought right now. */
    public void assertBookable(Slot s, Long userId) {
        Mentor m = s.getMentor();
        if (m == null || !m.isApprovedMentor() || Boolean.FALSE.equals(m.getIsAvailable())) {
            throw ApiException.conflict("This mentor is not accepting bookings right now");
        }
        if (m.getPricePerHour() == null || m.getPricePerHour() <= 0) {
            throw ApiException.conflict("This mentor has not set a price yet");
        }
        if (s.isBooked()) throw ApiException.conflict("This slot has already been booked");
        if (!start(s).isAfter(time.now())) throw ApiException.conflict("This slot has already started");
        if (isHeldByOther(s, userId)) {
            throw ApiException.conflict("Someone is completing payment for this slot. Please try again in a few minutes.");
        }
    }

    @Transactional
    public Slot add(Long mentorId, SlotRequest req) {
        if (req == null) throw ApiException.badRequest("Request body is required");
        Mentor mentor = mentors.findById(mentorId).orElseThrow(() -> ApiException.notFound("Mentor not found"));

        LocalDate date = TimeService.parseDate(req.date());
        LocalTime st = TimeService.parseTime(req.startTime());
        LocalTime et = TimeService.parseTime(req.endTime());
        if (!et.isAfter(st)) throw ApiException.badRequest("End time must be after start time");
        long minutes = Duration.between(st, et).toMinutes();
        if (minutes < MIN_MINUTES || minutes > MAX_MINUTES) {
            throw ApiException.badRequest("A slot must be between " + MIN_MINUTES + " and " + MAX_MINUTES + " minutes long");
        }
        if (!LocalDateTime.of(date, st).isAfter(time.now())) throw ApiException.badRequest("Slot must start in the future");
        if (date.isAfter(time.today().plusDays(MAX_DAYS_AHEAD))) {
            throw ApiException.badRequest("Slots can be created at most " + MAX_DAYS_AHEAD + " days ahead");
        }

        String d = date.toString();
        var retired = bookings.findRetiredSlotIds(mentorId);
        for (Slot other : slots.findByMentor_IdAndDate(mentorId, d)) {
            if (retired.contains(other.getId())) continue;
            LocalTime os = TimeService.parseTime(other.getStartTime());
            LocalTime oe = TimeService.parseTime(other.getEndTime());
            if (st.isBefore(oe) && os.isBefore(et)) {
                throw ApiException.conflict("This slot overlaps with your slot " + other.getStartTime() + "-" + other.getEndTime());
            }
        }

        Slot slot = new Slot();
        slot.setMentor(mentor);
        slot.setDate(d);
        slot.setStartTime(st.toString());
        slot.setEndTime(et.toString());
        slot.setBooked(false);
        return slots.save(slot);
    }

    /** Public: future, unbooked, not currently held slots of an approved, available mentor. */
    @Transactional(readOnly = true)
    public List<Slot> available(Long mentorId) {
        Mentor m = mentors.findById(mentorId).orElse(null);
        if (m == null || !m.isApprovedMentor() || Boolean.FALSE.equals(m.getIsAvailable())) return List.of();
        LocalDateTime now = time.now();
        return slots.findByMentor_IdAndBookedOrderByDateAscStartTimeAsc(mentorId, false).stream()
                .filter(s -> start(s).isAfter(now))
                .filter(s -> !isHeldByOther(s, null))
                .toList();
    }

    /** Mentor's own slots (booked and free) from yesterday onward. */
    @Transactional(readOnly = true)
    public List<Slot> mine(Long mentorId) {
        LocalDate from = time.today().minusDays(1);
        var retired = bookings.findRetiredSlotIds(mentorId);
        return slots.findByMentor_IdOrderByDateAscStartTimeAsc(mentorId).stream()
                .filter(s -> !retired.contains(s.getId()))
                .filter(s -> !TimeService.parseDate(s.getDate()).isBefore(from))
                .toList();
    }

    @Transactional
    public void delete(Long mentorId, Long slotId) {
        Slot s = slots.findByIdForUpdate(slotId).orElseThrow(() -> ApiException.notFound("Slot not found"));
        if (!s.getMentor().getId().equals(mentorId)) throw ApiException.forbidden();
        if (s.isBooked()) throw ApiException.conflict("Booked slots cannot be deleted. Cancel the booking instead.");
        if (isHeldByOther(s, null)) throw ApiException.conflict("A student is paying for this slot right now. Try again in a few minutes.");
        // Abandoned (unpaid) orders may still reference the slot; detach them. A late payment
        // for such an order is then refunded automatically.
        em.createQuery("UPDATE Payment p SET p.slot = null WHERE p.slot.id = :id")
                .setParameter("id", slotId).executeUpdate();
        slots.delete(s);
    }
}
