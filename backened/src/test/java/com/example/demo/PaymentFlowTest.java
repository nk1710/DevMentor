package com.example.demo;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentFlowTest extends IntegrationTestBase {

    private final AtomicInteger orders = new AtomicInteger();

    @BeforeEach
    void gatewayStubs() throws Exception {
        reset(gateway);
        when(gateway.isConfigured()).thenReturn(true);
        when(gateway.keyId()).thenReturn("rzp_test_dummy");
        when(gateway.createOrder(anyInt(), anyString(), any())).thenAnswer(i -> "order_" + orders.incrementAndGet() + "_" + SEQ.incrementAndGet());
        when(gateway.verifyPaymentSignature(anyString(), anyString(), eq("good-signature"))).thenReturn(true);
        when(gateway.refund(anyString(), anyInt())).thenReturn("rfnd_1");
    }

    private String createOrder(Account user, long slotId) throws Exception {
        return read(send(post("/api/payments/create-order").param("slotId", String.valueOf(slotId)), user.token(), null)
                .andExpect(status().isOk())).get("orderId").asText();
    }

    private org.springframework.test.web.servlet.ResultActions pay(Account user, String orderId, String paymentId, String sig) throws Exception {
        return send(post("/api/payments/verify").param("razorpayOrderId", orderId)
                .param("razorpayPaymentId", paymentId).param("razorpaySignature", sig), user.token(), null);
    }

    @Test
    void priceIsProratedBySlotLengthPlusGst() throws Exception {
        Account mentor = approvedMentor(); // ₹1000/hour
        long slot = addSlot(mentor, daysAhead(3), 30);
        send(get("/api/payments/quote").param("slotId", String.valueOf(slot)), student().token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.baseAmount").value(50000))
                .andExpect(jsonPath("$.gstAmount").value(9000))
                .andExpect(jsonPath("$.totalAmount").value(59000));
    }

    @Test
    void fullBookingFlowIsIdempotentAndBoundToTheOrder() throws Exception {
        Account mentor = approvedMentor();
        long slot = addSlot(mentor, daysAhead(3), 60);
        Account buyer = student();
        Account other = student();

        String orderId = createOrder(buyer, slot);
        pay(buyer, orderId, "pay_1", "forged").andExpect(status().isBadRequest());
        pay(other, orderId, "pay_1", "good-signature").andExpect(status().isForbidden());

        long bookingId = read(pay(buyer, orderId, "pay_1", "good-signature")
                .andExpect(status().isOk()).andExpect(jsonPath("$.amount").value(118000))).get("bookingId").asLong();
        // replaying the same payment returns the same booking, never a second one
        long again = read(pay(buyer, orderId, "pay_1", "good-signature").andExpect(status().isOk())).get("bookingId").asLong();
        assertThat(again).isEqualTo(bookingId);
        JsonNode mine = read(send(get("/api/bookings/user"), buyer.token(), null));
        assertThat(mine.size()).isEqualTo(1);
        assertThat(mine.get(0).get("roomId").asText()).startsWith("dm-");

        // slot is gone from the public list
        JsonNode available = read(send(get("/api/slots/available/" + mentor.id()), null, null));
        assertThat(available.size()).isZero();
        verify(gateway, never()).refund(anyString(), anyInt());
    }

    @Test
    void slotIsHeldDuringCheckout() throws Exception {
        Account mentor = approvedMentor();
        long slot = addSlot(mentor, daysAhead(3), 60);
        createOrder(student(), slot);
        send(post("/api/payments/create-order").param("slotId", String.valueOf(slot)), student().token(), null)
                .andExpect(status().isConflict());
    }

    @Test
    void paymentForUnavailableSlotIsRefundedAutomatically() throws Exception {
        Account mentor = approvedMentor();
        long slot = addSlot(mentor, daysAhead(3), 60);
        Account first = student();
        String orderId = createOrder(first, slot);
        // the mentor deletes the slot while the student is in checkout... (blocked while held)
        send(delete("/api/slots/" + slot), mentor.token(), null).andExpect(status().isConflict());
        // ...so instead the mentor is deactivated by the admin before payment completes
        send(put("/api/mentors/" + mentor.id() + "/approval").param("approved", "false"), adminLogin().token(), null)
                .andExpect(status().isOk());
        pay(first, orderId, "pay_r", "good-signature")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value("REFUNDED"));
        verify(gateway).refund("pay_r", 118000);
    }

    @Test
    void webhookCreatesBookingWhenBrowserNeverReturns() throws Exception {
        Account mentor = approvedMentor();
        long slot = addSlot(mentor, daysAhead(4), 60);
        Account buyer = student();
        String orderId = createOrder(buyer, slot);
        String payload = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_w\",\"order_id\":\"" + orderId + "\"}}}}";

        when(gateway.verifyWebhookSignature(eq(payload), eq("bad"))).thenReturn(false);
        mvc.perform(post("/api/payments/webhook").content(payload).contentType("application/json")
                .header("X-Razorpay-Signature", "bad")).andExpect(status().isBadRequest());

        when(gateway.verifyWebhookSignature(eq(payload), eq("whsig"))).thenReturn(true);
        mvc.perform(post("/api/payments/webhook").content(payload).contentType("application/json")
                .header("X-Razorpay-Signature", "whsig")).andExpect(status().isOk());
        assertThat(read(send(get("/api/bookings/user"), buyer.token(), null)).size()).isEqualTo(1);

        // the late browser callback finds the existing booking
        pay(buyer, orderId, "pay_w", "good-signature").andExpect(status().isOk());
        assertThat(read(send(get("/api/bookings/user"), buyer.token(), null)).size()).isEqualTo(1);
    }

    @Test
    void cancellationRefundsPerPolicyAndRepublishesSlot() throws Exception {
        Account mentor = approvedMentor();
        long slot = addSlot(mentor, daysAhead(5), 60);
        Account buyer = student();
        String orderId = createOrder(buyer, slot);
        long bookingId = read(pay(buyer, orderId, "pay_c", "good-signature")).get("bookingId").asLong();

        send(put("/api/bookings/" + bookingId + "/cancel"), student().token(), Map.of("text", "x")).andExpect(status().isForbidden());
        send(put("/api/bookings/" + bookingId + "/cancel"), buyer.token(), Map.of("text", "Plans changed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.refundAmount").value(118000))
                .andExpect(jsonPath("$.refundStatus").value("INITIATED"));
        verify(gateway).refund("pay_c", 118000);
        assertThat(read(send(get("/api/slots/available/" + mentor.id()), null, null)).size()).isEqualTo(1);
        send(put("/api/bookings/" + bookingId + "/cancel"), buyer.token(), null).andExpect(status().isConflict());
    }

    @Test
    void videoTokenOnlyForParticipantsInsideJoinWindow() throws Exception {
        Account mentor = approvedMentor();
        // A slot starting within the 15-minute join window. Slots can't cross midnight, so near
        // the end of the day use the slot starting at 00:00 instead.
        var now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"));
        var soon = now.plusMinutes(1).truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
        int length = (int) Math.min(30, java.time.Duration.between(soon.toLocalTime(), java.time.LocalTime.MAX).toMinutes());
        if (length < 15) {
            soon = soon.toLocalDate().plusDays(1).atStartOfDay();
            length = 30;
        }
        org.junit.jupiter.api.Assumptions.assumeTrue(java.time.Duration.between(now, soon).toMinutes() < 15,
                "no valid slot inside the join window at this minute");
        long nearSlot = addSlot(mentor, soon, length);
        long farSlot = addSlot(mentor, daysAhead(7), 60);
        Account buyer = student();

        String o1 = createOrder(buyer, nearSlot);
        pay(buyer, o1, "pay_v1", "good-signature").andExpect(status().isOk());
        String o2 = createOrder(buyer, farSlot);
        pay(buyer, o2, "pay_v2", "good-signature").andExpect(status().isOk());

        JsonNode bookings = read(send(get("/api/bookings/user"), buyer.token(), null));
        String nearRoom = null, farRoom = null;
        for (JsonNode b : bookings) {
            if (b.get("slot").get("id").asLong() == nearSlot) nearRoom = b.get("roomId").asText();
            else farRoom = b.get("roomId").asText();
        }

        JsonNode t = read(send(get("/api/agora/token").param("channelName", nearRoom), buyer.token(), null)
                .andExpect(status().isOk()));
        assertThat(t.get("token").asText()).startsWith("007");
        long studentUid = t.get("uid").asLong();
        long mentorUid = read(send(get("/api/agora/token").param("channelName", nearRoom), mentor.token(), null)
                .andExpect(status().isOk())).get("uid").asLong();
        assertThat(studentUid).isNotEqualTo(mentorUid);

        send(get("/api/agora/token").param("channelName", nearRoom), student().token(), null).andExpect(status().isForbidden());
        send(get("/api/agora/token").param("channelName", farRoom), buyer.token(), null).andExpect(status().isConflict());
    }

    @Test
    void uploadedFilesAreStoredAndServed() throws Exception {
        Account u = student();
        byte[] pdf = "%PDF-1.4 test document body".getBytes();
        JsonNode res = read(mvc.perform(multipart("/api/files/upload")
                .file(new MockMultipartFile("file", "cv.pdf", "application/pdf", pdf)).param("type", "resume")
                .header("Authorization", "Bearer " + u.token())).andExpect(status().isOk()));
        String url = res.get("url").asText();
        mvc.perform(get(url)).andExpect(status().isOk());
        send(put("/api/users/profile/" + u.id()), u.token(), Map.of("resumeUrl", url)).andExpect(status().isOk());

        mvc.perform(multipart("/api/files/upload")
                .file(new MockMultipartFile("file", "cv.pdf", "application/pdf", "<html>not a pdf</html>".getBytes()))
                .param("type", "resume").header("Authorization", "Bearer " + u.token()))
                .andExpect(status().isBadRequest());
        send(put("/api/users/profile/" + u.id()), u.token(), Map.of("linkedinUrl", "javascript:alert(1)"))
                .andExpect(status().isBadRequest());
    }
}
