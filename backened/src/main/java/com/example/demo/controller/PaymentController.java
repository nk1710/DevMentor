package com.example.demo.controller;

import com.example.demo.security.AuthPrincipal;
import com.example.demo.service.PaymentService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    /** Price breakdown for a slot (computed on the server). */
    @GetMapping("/quote")
    public Map<String, Object> quote(@AuthenticationPrincipal AuthPrincipal me, @RequestParam Long slotId) {
        return payments.quote(me.id(), slotId);
    }

    @PostMapping("/create-order")
    public Map<String, Object> createOrder(@AuthenticationPrincipal AuthPrincipal me,
                                           @RequestParam Long slotId,
                                           @RequestParam(required = false) Long mentorId) {
        return payments.createOrder(me.id(), slotId, mentorId);
    }

    /** mentorId / slotId are accepted for backward compatibility but ignored: the order defines them. */
    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verify(@AuthenticationPrincipal AuthPrincipal me,
                                                      @RequestParam String razorpayOrderId,
                                                      @RequestParam String razorpayPaymentId,
                                                      @RequestParam String razorpaySignature) {
        PaymentService.Outcome o = payments.verify(me.id(), razorpayOrderId, razorpayPaymentId, razorpaySignature);
        Map<String, Object> body = new LinkedHashMap<>();
        if ("BOOKED".equals(o.status())) {
            body.put("success", true);
            body.put("bookingId", o.bookingId());
            body.put("paymentId", o.paymentId());
            body.put("amount", o.amount());
            return ResponseEntity.ok(body);
        }
        body.put("success", false);
        body.put("status", o.status());
        body.put("error", o.message());
        return ResponseEntity.status(409).body(body);
    }

    @GetMapping("/admin/refund-issues")
    public java.util.List<Map<String, Object>> refundIssues() {
        return payments.refundIssues();
    }

    @PutMapping("/admin/{paymentId}/mark-refunded")
    public Map<String, String> markRefunded(@PathVariable Long paymentId) {
        payments.markRefunded(paymentId);
        return Map.of("result", "REFUNDED");
    }

    /** Razorpay webhook. Configure in Razorpay Dashboard -> Webhooks with events payment.captured and order.paid. */
    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(@RequestBody String payload,
                                        @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {
        payments.handleWebhook(payload, signature);
        return ResponseEntity.ok().build();
    }
}
