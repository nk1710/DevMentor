package com.example.demo.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/** Sends transactional emails asynchronously. Failures are logged, never thrown to the caller. */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final boolean enabled;
    private final boolean logLinks;
    private final String from;
    private final String frontendUrl;

    public EmailService(ObjectProvider<JavaMailSender> mailSender,
                        @Value("${app.mail.enabled:false}") boolean enabled,
                        @Value("${app.mail.log-links:false}") boolean logLinks,
                        @Value("${app.mail.from}") String from,
                        @Value("${app.frontend-url}") String frontendUrl) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.logLinks = logLinks;
        this.from = from;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    public boolean isEnabled() { return enabled; }

    public String link(String path, String token) {
        return frontendUrl + path + "?token=" + token;
    }

    @Async
    public void send(String to, String subject, String body) {
        if (to == null || to.isBlank()) return;
        if (!enabled) {
            log.debug("Mail disabled; not sending '{}'", subject);
            return;
        }
        try {
            JavaMailSender sender = mailSender.getIfAvailable();
            if (sender == null) {
                log.warn("Mail enabled but no JavaMailSender configured");
                return;
            }
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(from);
            msg.setTo(to);
            msg.setSubject(subject);
            msg.setText(body + "\n\n- Team DevMentor");
            sender.send(msg);
        } catch (Exception e) {
            log.error("Failed to send email '{}': {}", subject, e.getMessage());
        }
    }

    /** Emails a one-time link. When mail is disabled the link is only logged if explicitly allowed (local dev). */
    @Async
    public void sendLink(String to, String subject, String intro, String path, String token) {
        String url = link(path, token);
        if (!enabled) {
            if (logLinks) log.info("[mail disabled] {} for {}: {}", subject, to, url);
            return;
        }
        send(to, subject, intro + "\n\n" + url + "\n\nIf you did not request this, you can ignore this email.");
    }
}
