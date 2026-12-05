package com.example.demo.controller;

import com.example.demo.common.ApiException;
import com.example.demo.common.InputRules;
import com.example.demo.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Contact form: forwards the message to the support inbox. */
@RestController
@RequestMapping("/api/contact")
public class ContactController {

    private static final Logger log = LoggerFactory.getLogger(ContactController.class);

    public record ContactRequest(String name, String email, String subject, String message, String website) {}

    private final EmailService email;
    private final String supportEmail;

    public ContactController(EmailService email, @Value("${app.support-email}") String supportEmail) {
        this.email = email;
        this.supportEmail = supportEmail;
    }

    @PostMapping
    public Map<String, String> send(@RequestBody ContactRequest req) {
        if (req == null) throw ApiException.badRequest("Request body is required");
        // "website" is a hidden honeypot field: bots fill it, people don't.
        if (req.website() != null && !req.website().isBlank()) return Map.of("message", "Thanks! We'll get back to you soon.");
        String name = InputRules.requiredText(req.name(), 100, "Name");
        String from = InputRules.email(req.email());
        String subject = InputRules.text(req.subject(), 150, "Subject");
        String message = InputRules.requiredText(req.message(), 5000, "Message");
        if (!email.isEnabled()) log.warn("Contact form message from {} could not be emailed: mail is disabled", from);
        email.send(supportEmail, "[Contact] " + (subject == null ? "New message" : subject),
                "From: " + name + " <" + from + ">\n\n" + message);
        return Map.of("message", "Thanks! We'll get back to you soon.");
    }
}
