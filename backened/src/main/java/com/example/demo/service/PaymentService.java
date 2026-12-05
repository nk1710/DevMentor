package com.example.demo.service;

import com.example.demo.common.ApiException;
import com.example.demo.common.TimeService;
import com.example.demo.entity.*;
import com.example.demo.repository.*;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Session payments.
 *
 * Flow: quote -> createOrder (holds the slot for N minutes) -> customer pays in Razorpay checkout
 * -> finalize, triggered by BOTH the browser callback (/verify) and the Razorpay webhook,
 * whichever arrives first. Finalize is idempotent (row lock on the payment) and everything it
 * needs (user, mentor, slot, amount) comes from the server-side payment record, never from the
 * client. If the slot can no longer be booked, the payment is refunded automatically.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    public static final double GST_RATE = 0.18;

    private final PaymentRepository payments;
    private final BookingRepository bookings;
    private final SlotRepository slots;
    private final UserRepository users;
    private final MentorRepository mentors;
    private final SlotService slotService;
    private final RazorpayGateway gateway;
    private final TimeService time;
    private final EmailService email;
    private final int holdMinutes;

    public PaymentService(PaymentRepository payments, BookingRepository bookings, SlotRepository slots,
                          UserRepository users, MentorRepository mentors, SlotService slotService,
                          RazorpayGateway gateway, TimeService time, EmailService email,
                          @Value("${app.payment.slot-hold-minutes:15}") int holdMinutes) {
        this.payments = payments;
        this.bookings = bookings;
        this.slots = slots;
        this.users = users;
        this.mentors = mentors;
        this.slotService = slotService;
        this.gateway = gateway;
        this.time = time;
        this.email = email;
        this.holdMinutes = holdMinutes;
    }

    public record Price(int durationMinutes, int baseAmount, int gstAmount, int totalAmount) {}

    /** Price is the mentor's hourly rate pro-rated to the slot length, plus GST. All amounts in paise. */
    public static Price price(Mentor mentor, Slot slot) {
        int minutes = SlotService.durationMinutes(slot);
        int base = (int) Math.round(mentor.getPricePerHour() * 100.0 * minutes / 60.0);
        if (base < 100) throw ApiException.conflict("Session price is below the minimum of ₹1");
        int gst = (int) Math.round(base * GST_RATE);
        return new Price(minutes, base, gst, base + gst);
    }

    private Map<String, Object> describe(Slot slot, Mentor mentor, Price p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("slotId", slot.getId());
        m.put("mentorId", mentor.getId());
        m.put("mentorName", mentor.getName());
        m.put("mentorSkills", mentor.getSkills());
        m.put("mentorExperience", mentor.getExperience());
        m.put("date", slot.getDate());
        m.put("startTime", slot.getStartTime());
        m.put("endTime", slot.getEndTime());
        m.put("durationMinutes", p.durationMinutes());
        m.put("baseAmount", p.baseAmount());
        m.put("gstAmount", p.gstAmount());
        m.put("totalAmount", p.totalAmount());
        m.put("currency", "INR");
        return m;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> quote(Long userId, Long slotId) {
        Slot slot = slots.findByIdWithMentor(slotId).orElseThrow(() -> ApiException.notFound("Slot not found"));
        slotService.assertBookable(slot, userId);
        return describe(slot, slot.getMentor(), price(slot.getMentor(), slot));
    }

    @Transactional
    public Map<String, Object> createOrder(Long userId, Long slotId, Long mentorIdHint) {
        if (!gateway.isConfigured()) {
            log.error("Razorpay keys are not configured");
            throw ApiException.unavailable("Payments are temporarily unavailable. Please try again later.");
        }
        User user = users.findById(userId).orElseThrow(ApiException::unauthorized);
        Slot slot = slots.findByIdForUpdate(slotId).orElseThrow(() -> ApiException.notFound("Slot not found"));
        Mentor mentor = mentors.findById(slot.getMentor().getId())
                .orElseThrow(() -> ApiException.notFound("Mentor not found"));
        if (mentorIdHint != null && !mentorIdHint.equals(mentor.getId())) {
            throw ApiException.badRequest("Slot does not belong to this mentor");
        }
        slotService.assertBookable(slot, userId);
        Price p = price(mentor, slot);

        String orderId;
        try {
            JSONObject notes = new JSONObject();
            notes.put("slotId", String.valueOf(slot.getId()));
            notes.put("mentorId", String.valueOf(mentor.getId()));
            notes.put("userId", String.valueOf(user.getId()));
            orderId = gateway.createOrder(p.totalAmount(), "slot_" + slot.getId() + "_" + System.currentTimeMillis(), notes);
        } catch (Exception e) {
            log.error("Razorpay order creation failed: {}", e.getMessage());
            throw ApiException.unavailable("Payment gateway error. Please try again.");
        }

        // Hold the slot so nobody else can pay for it while this user is in checkout.
        slot.setHoldUserId(user.getId());
        slot.setHoldExpiresAt(time.now().plusMinutes(holdMinutes));

        Payment payment = new Payment();
        payment.setRazorpayOrderId(orderId);
        payment.setAmount(p.totalAmount());
        payment.setBaseAmount(p.baseAmount());
        payment.setCurrency("INR");
        payment.setStatus(Payment.CREATED);
        payment.setUser(user);
        payment.setMentor(mentor);
        payment.setSlot(slot);
        payments.save(payment);

        Map<String, Object> res = describe(slot, mentor, p);
        res.put("orderId", orderId);
        res.put("amount", p.totalAmount());
        res.put("keyId", gateway.keyId());
        res.put("holdMinutes", holdMinutes);
        return res;
    }

    public record Outcome(String status, Long bookingId, String paymentId, Integer amount, String message) {}

    /** Browser callback after checkout. */
    @Transactional
    public Outcome verify(Long userId, String orderId, String paymentId, String signature) {
        if (orderId == null || paymentId == null || signature == null) {
            throw ApiException.badRequest("Missing payment details");
        }
        if (!gateway.verifyPaymentSignature(orderId, paymentId, signature)) {
            log.warn("Invalid payment signature for order {}", orderId);
            throw ApiException.badRequest("Payment verification failed");
        }
        return finalizePayment(orderId, paymentId, signature, userId);
    }

    /** Razorpay webhook (payment.captured / order.paid). Covers users who close the browser after paying. */
    @Transactional
    public void handleWebhook(String payload, String signature) {
        if (!gateway.verifyWebhookSignature(payload, signature)) {
            throw ApiException.badRequest("Invalid webhook signature");
        }
        JSONObject json = new JSONObject(payload);
        String event = json.optString("event");
        if (!"payment.captured".equals(event) && !"order.paid".equals(event)) return;
        JSONObject entity = json.optJSONObject("payload") == null ? null
                : json.getJSONObject("payload").optJSONObject("payment") == null ? null
                : json.getJSONObject("payload").getJSONObject("payment").optJSONObject("entity");
        if (entity == null) return;
        String orderId = entity.optString("order_id", null);
        String paymentId = entity.optString("id", null);
        if (orderId == null || paymentId == null) return;
        if (payments.findByRazorpayOrderId(orderId).isEmpty()) {
            log.info("Webhook for unknown order {} ignored", orderId);
            return;
        }
        finalizePayment(orderId, paymentId, null, null);
    }

    private Outcome finalizePayment(String orderId, String paymentId, String signature, Long expectedUserId) {
        Payment payment = payments.findByOrderIdForUpdate(orderId)
                .orElseThrow(() -> ApiException.notFound("Payment not found"));
        if (expectedUserId != null && !payment.getUser().getId().equals(expectedUserId)) {
            throw ApiException.forbidden();
        }

        switch (payment.getStatus()) {
            case Payment.CAPTURED -> {
                if (!paymentId.equals(payment.getRazorpayPaymentId())) {
                    // A second, different payment for an already-fulfilled order: give it back.
                    log.warn("Duplicate payment {} for fulfilled order {}", paymentId, orderId);
                    safeRefund(paymentId, payment.getAmount());
                }
                return new Outcome("BOOKED", payment.getBookingId(), payment.getRazorpayPaymentId(),
                        payment.getAmount(), "Booking confirmed");
            }
            case Payment.REFUNDED -> {
                return new Outcome("REFUNDED", null, payment.getRazorpayPaymentId(), payment.getAmount(),
                        "This slot was no longer available. Your payment has been refunded.");
            }
            case Payment.REFUND_FAILED -> {
                return new Outcome("REFUND_FAILED", null, payment.getRazorpayPaymentId(), payment.getAmount(),
                        "This slot was no longer available. Our team will refund you within 48 hours.");
            }
            default -> { /* CREATED: continue */ }
        }

        payment.setRazorpayPaymentId(paymentId);
        if (signature != null) payment.setRazorpaySignature(signature);

        Slot slot = payment.getSlot() == null ? null
                : slots.findByIdForUpdate(payment.getSlot().getId()).orElse(null);
        Mentor mentor = payment.getMentor();
        User user = payment.getUser();

        String problem = null;
        if (slot == null) problem = "slot deleted";
        else if (slot.isBooked()) problem = "slot already booked";
        else if (slotService.isHeldByOther(slot, user.getId())) problem = "slot held by another user";
        else if (!SlotService.start(slot).isAfter(time.now())) problem = "slot already started";
        else if (!mentor.isApprovedMentor()) problem = "mentor deactivated";

        if (problem != null) {
            log.warn("Order {} paid but cannot be fulfilled ({}); refunding", orderId, problem);
            boolean refunded = safeRefund(paymentId, payment.getAmount());
            payment.setStatus(refunded ? Payment.REFUNDED : Payment.REFUND_FAILED);
            email.send(user.getEmail(), "Your DevMentor payment has been refunded",
                    "Hi " + user.getName() + ",\n\nThe slot you paid for was no longer available, so the full amount of ₹"
                    + rupees(payment.getAmount()) + " " + (refunded ? "has been refunded" : "will be refunded by our team within 48 hours")
                    + ". Refunds take 5-7 business days to reach your account.");
            return refunded
                    ? new Outcome("REFUNDED", null, paymentId, payment.getAmount(),
                        "Sorry, this slot was just booked by someone else. Your payment has been refunded.")
                    : new Outcome("REFUND_FAILED", null, paymentId, payment.getAmount(),
                        "Sorry, this slot was just booked by someone else. Our team will refund you within 48 hours.");
        }

        slot.setBooked(true);
        slot.setHoldUserId(null);
        slot.setHoldExpiresAt(null);

        Booking booking = new Booking();
        booking.setUser(user);
        booking.setMentor(mentor);
        booking.setSlot(slot);
        booking.setStatus(Booking.CONFIRMED);
        booking.setRoomId(newRoomId("dm-"));
        booking.setPaymentId(paymentId);
        booking.setAmountPaid(payment.getAmount());
        booking.setBaseAmount(payment.getBaseAmount());
        booking.setRefundStatus("NONE");
        booking = bookings.save(booking);

        payment.setStatus(Payment.CAPTURED);
        payment.setBookingId(booking.getId());
        mentor.setTotalSessions((mentor.getTotalSessions() == null ? 0 : mentor.getTotalSessions()) + 1);

        String when = describeWhen(slot);
        email.send(user.getEmail(), "Booking confirmed: session with " + mentor.getName(),
                "Hi " + user.getName() + ",\n\nYour session with " + mentor.getName() + " is confirmed for " + when
                + ".\nAmount paid: ₹" + rupees(payment.getAmount()) + " (payment " + paymentId + ").\n"
                + "Join from your dashboard up to 15 minutes before the start time.");
        email.send(mentor.getEmail(), "New booking from " + user.getName(),
                "Hi " + mentor.getName() + ",\n\n" + user.getName() + " booked your slot on " + when
                + ".\nStart the session from your mentor dashboard.");

        return new Outcome("BOOKED", booking.getId(), paymentId, payment.getAmount(), "Booking confirmed");
    }

    /** Admin: paid orders whose automatic refund failed and must be refunded manually. */
    @Transactional(readOnly = true)
    public java.util.List<Map<String, Object>> refundIssues() {
        return payments.findByStatusWithDetails(Payment.REFUND_FAILED).stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("orderId", p.getRazorpayOrderId());
            m.put("paymentId", p.getRazorpayPaymentId());
            m.put("amount", p.getAmount());
            m.put("userName", p.getUser() == null ? null : p.getUser().getName());
            m.put("userEmail", p.getUser() == null ? null : p.getUser().getEmail());
            m.put("mentorName", p.getMentor() == null ? null : p.getMentor().getName());
            m.put("updatedAt", p.getUpdatedAt() == null ? null : p.getUpdatedAt().toString());
            return m;
        }).toList();
    }

    /** Admin: mark a failed refund as handled after refunding it in the Razorpay dashboard. */
    @Transactional
    public void markRefunded(Long paymentId) {
        Payment p = payments.findById(paymentId).orElseThrow(() -> ApiException.notFound("Payment not found"));
        if (!Payment.REFUND_FAILED.equals(p.getStatus())) throw ApiException.conflict("This payment does not need a manual refund");
        p.setStatus(Payment.REFUNDED);
    }

    /** @return true if Razorpay accepted the refund. */
    boolean safeRefund(String paymentId, int amountPaise) {
        try {
            gateway.refund(paymentId, amountPaise);
            return true;
        } catch (Exception e) {
            log.error("REFUND FAILED for payment {} (amount {} paise): {}. Manual refund required.",
                    paymentId, amountPaise, e.getMessage());
            return false;
        }
    }

    public static String newRoomId(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "");
    }

    public static String rupees(Integer paise) {
        return paise == null ? "0.00" : String.format("%.2f", paise / 100.0);
    }

    static String describeWhen(Slot slot) {
        return TimeService.parseDate(slot.getDate()).format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))
                + ", " + slot.getStartTime() + "-" + slot.getEndTime() + " IST";
    }
}
