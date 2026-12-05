package com.example.demo.service;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Refund;
import com.razorpay.Utils;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Thin wrapper around the Razorpay SDK (mockable in tests). */
@Component
public class RazorpayGateway {

    private final String keyId;
    private final String keySecret;
    private final String webhookSecret;

    public RazorpayGateway(@Value("${razorpay.key-id:}") String keyId,
                           @Value("${razorpay.key-secret:}") String keySecret,
                           @Value("${razorpay.webhook-secret:}") String webhookSecret) {
        this.keyId = keyId;
        this.keySecret = keySecret;
        this.webhookSecret = webhookSecret;
    }

    public boolean isConfigured() {
        return !keyId.isBlank() && !keySecret.isBlank();
    }

    public String keyId() { return keyId; }

    private RazorpayClient client() throws RazorpayException {
        return new RazorpayClient(keyId, keySecret);
    }

    /** Creates an auto-captured order and returns its id. */
    public String createOrder(int amountPaise, String receipt, JSONObject notes) throws RazorpayException {
        JSONObject req = new JSONObject();
        req.put("amount", amountPaise);
        req.put("currency", "INR");
        req.put("receipt", receipt);
        req.put("payment_capture", 1);
        req.put("notes", notes);
        Order order = client().orders.create(req);
        return order.get("id");
    }

    public boolean verifyPaymentSignature(String orderId, String paymentId, String signature) {
        try {
            JSONObject attrs = new JSONObject();
            attrs.put("razorpay_order_id", orderId);
            attrs.put("razorpay_payment_id", paymentId);
            attrs.put("razorpay_signature", signature);
            return Utils.verifyPaymentSignature(attrs, keySecret);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isWebhookConfigured() { return !webhookSecret.isBlank(); }

    public boolean verifyWebhookSignature(String payload, String signature) {
        if (webhookSecret.isBlank() || signature == null) return false;
        try {
            return Utils.verifyWebhookSignature(payload, signature, webhookSecret);
        } catch (Exception e) {
            return false;
        }
    }

    /** Refunds the given amount (paise) and returns the refund id. */
    public String refund(String paymentId, int amountPaise) throws RazorpayException {
        JSONObject req = new JSONObject();
        req.put("amount", amountPaise);
        req.put("speed", "normal");
        Refund refund = client().payments.refund(paymentId, req);
        return refund.get("id");
    }
}
