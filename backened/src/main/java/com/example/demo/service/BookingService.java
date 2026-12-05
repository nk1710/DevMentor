package com.example.demo.service;

import com.example.demo.common.ApiException;
import com.example.demo.common.InputRules;
import com.example.demo.common.TimeService;
import com.example.demo.entity.Booking;
import com.example.demo.entity.Mentor;
import com.example.demo.entity.Slot;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.SlotRepository;
import com.example.demo.security.AuthPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class BookingService {

    private final BookingRepository bookings;
    private final SlotRepository slots;
    private final PaymentService paymentService;
    private final TimeService time;
    private final EmailService email;

    public BookingService(BookingRepository bookings, SlotRepository slots, PaymentService paymentService,
                          TimeService time, EmailService email) {
        this.bookings = bookings;
        this.slots = slots;
        this.paymentService = paymentService;
        this.time = time;
        this.email = email;
    }

    @Transactional(readOnly = true)
    public List<Booking> forUser(Long userId) {
        return bookings.findByUserIdOrderByIdDesc(userId);
    }

    @Transactional(readOnly = true)
    public List<Booking> forMentor(AuthPrincipal me, Long mentorId) {
        if (!MentorService.isOwnerOrAdmin(me, mentorId)) throw ApiException.forbidden();
        return bookings.findByMentorIdOrderByIdDesc(mentorId);
    }

    @Transactional(readOnly = true)
    public List<Booking> all() {
        return bookings.findAllWithDetails();
    }

    /**
     * Refund policy (matches the published Refund Policy):
     * student cancels 24h+ before: 100%, 12-24h: 50%, under 12h: 0%.
     * Mentor or admin cancels: 100%.
     */
    static int refundPercent(String cancelledBy, Duration untilStart) {
        if (!AuthPrincipal.USER.equals(cancelledBy)) return 100;
        long hours = untilStart.toHours();
        if (hours >= 24) return 100;
        if (hours >= 12) return 50;
        return 0;
    }

    @Transactional
    public Booking cancel(AuthPrincipal me, Long bookingId, String rawReason) {
        Booking b = bookings.findByIdWithDetails(bookingId).orElseThrow(() -> ApiException.notFound("Booking not found"));
        boolean isStudent = me.isUser() && b.getUser().getId().equals(me.id());
        boolean isMentor = me.is(AuthPrincipal.MENTOR, b.getMentor().getId());
        if (!isStudent && !isMentor && !me.isAdmin()) throw ApiException.forbidden();
        if (!Booking.CONFIRMED.equals(b.getStatus())) throw ApiException.conflict("Only confirmed bookings can be cancelled");

        Slot slot = b.getSlot();
        LocalDateTime start = SlotService.start(slot);
        LocalDateTime now = time.now();
        if (!me.isAdmin() && !start.isAfter(now)) {
            throw ApiException.conflict("This session has already started and can no longer be cancelled");
        }

        String by = me.isAdmin() ? AuthPrincipal.ADMIN : isMentor ? AuthPrincipal.MENTOR : AuthPrincipal.USER;
        int pct = refundPercent(by, Duration.between(now, start));
        int paid = b.getAmountPaid() == null ? 0 : b.getAmountPaid();
        int refund = (int) Math.round(paid * pct / 100.0);

        b.setStatus(Booking.CANCELLED);
        b.setCancelledBy(by);
        b.setCancelReason(InputRules.text(rawReason, 500, "Reason"));
        b.setCancelledAt(now);
        b.setRefundAmount(refund);
        if (refund > 0 && b.getPaymentId() != null) {
            b.setRefundStatus(paymentService.safeRefund(b.getPaymentId(), refund) ? "INITIATED" : "FAILED");
        } else {
            b.setRefundStatus("NONE");
        }

        Mentor mentor = b.getMentor();
        mentor.setTotalSessions(Math.max(0, (mentor.getTotalSessions() == null ? 1 : mentor.getTotalSessions()) - 1));

        // A student cancellation frees the time again: publish a fresh slot (the old slot row stays
        // attached to this cancelled booking for the record).
        if (AuthPrincipal.USER.equals(by) && start.isAfter(now.plusMinutes(30))) {
            Slot again = new Slot();
            again.setMentor(mentor);
            again.setDate(slot.getDate());
            again.setStartTime(slot.getStartTime());
            again.setEndTime(slot.getEndTime());
            again.setBooked(false);
            slots.save(again);
        }

        String when = PaymentService.describeWhen(slot);
        String refundText = refund > 0
                ? "A refund of ₹" + PaymentService.rupees(refund) + " (" + pct + "%) "
                    + ("FAILED".equals(b.getRefundStatus()) ? "will be processed by our team within 48 hours." : "has been initiated and takes 5-7 business days.")
                : "No refund applies under our refund policy.";
        email.send(b.getUser().getEmail(), "Booking cancelled: " + when,
                "Hi " + b.getUser().getName() + ",\n\nYour session with " + mentor.getName() + " on " + when
                + " was cancelled by " + by.toLowerCase() + ".\n" + refundText);
        email.send(mentor.getEmail(), "Booking cancelled: " + when,
                "Hi " + mentor.getName() + ",\n\nThe session with " + b.getUser().getName() + " on " + when
                + " was cancelled by " + by.toLowerCase() + ".");
        return b;
    }

    @Transactional
    public Booking complete(AuthPrincipal me, Long bookingId) {
        Booking b = bookings.findByIdWithDetails(bookingId).orElseThrow(() -> ApiException.notFound("Booking not found"));
        if (!MentorService.isOwnerOrAdmin(me, b.getMentor().getId())) throw ApiException.forbidden();
        if (!Booking.CONFIRMED.equals(b.getStatus())) throw ApiException.conflict("Only confirmed bookings can be completed");
        if (SlotService.start(b.getSlot()).isAfter(time.now())) {
            throw ApiException.conflict("A session can be marked complete only after it starts");
        }
        b.setStatus(Booking.COMPLETED);
        return b;
    }

    private static final Set<String> ADMIN_STATUSES = Set.of(Booking.CONFIRMED, Booking.CANCELLED, Booking.COMPLETED);

    /** Admin status override. Cancelling goes through the refund flow. */
    @Transactional
    public Booking adminSetStatus(AuthPrincipal admin, Long bookingId, String status) {
        String s = status == null ? "" : status.trim().toUpperCase();
        if (!ADMIN_STATUSES.contains(s)) throw ApiException.badRequest("Invalid status");
        if (Booking.CANCELLED.equals(s)) return cancel(admin, bookingId, "Cancelled by admin");
        Booking b = bookings.findByIdWithDetails(bookingId).orElseThrow(() -> ApiException.notFound("Booking not found"));
        if (Booking.CANCELLED.equals(b.getStatus())) throw ApiException.conflict("Cancelled bookings cannot be reopened");
        b.setStatus(s);
        return b;
    }
}
