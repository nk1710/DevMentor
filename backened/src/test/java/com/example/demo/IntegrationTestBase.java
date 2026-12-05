package com.example.demo;

import com.example.demo.config.RateLimitingFilter;
import com.example.demo.service.LoginAttemptService;
import com.example.demo.service.RazorpayGateway;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTestBase {

    protected static final AtomicInteger SEQ = new AtomicInteger();
    protected static final String PASSWORD = "Passw0rd123";

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected RateLimitingFilter rateLimiter;
    @Autowired protected LoginAttemptService loginAttempts;
    @MockitoBean protected RazorpayGateway gateway;

    @BeforeEach
    void resetLimits() {
        rateLimiter.reset();
        loginAttempts.reset();
    }

    protected static String uniqueEmail(String prefix) {
        return prefix + SEQ.incrementAndGet() + "@example.com";
    }

    protected String body(Object o) throws Exception {
        return json.writeValueAsString(o);
    }

    protected JsonNode read(ResultActions r) throws Exception {
        String s = r.andReturn().getResponse().getContentAsString();
        return s.isEmpty() ? json.nullNode() : json.readTree(s);
    }

    protected ResultActions send(MockHttpServletRequestBuilder req, String token, Object payload) throws Exception {
        rateLimiter.reset();
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (payload != null) req.contentType(MediaType.APPLICATION_JSON).content(body(payload));
        return mvc.perform(req);
    }

    protected record Account(Long id, String email, String token) {}

    protected Account registerAndLogin(String kind, Map<String, Object> extra) throws Exception {
        String email = uniqueEmail(kind);
        var payload = new java.util.HashMap<String, Object>(Map.of("name", kind + " " + SEQ.get(), "email", email, "password", PASSWORD));
        payload.putAll(extra);
        JsonNode reg = read(send(post("/api/" + kind + "s/register"), null, payload).andExpect(status().isCreated()));
        JsonNode login = read(send(post("/api/" + kind + "s/login"), null, Map.of("email", email, "password", PASSWORD))
                .andExpect(status().isOk()));
        return new Account(reg.get("id").asLong(), email, login.get("token").asText());
    }

    protected Account student() throws Exception {
        return registerAndLogin("user", Map.of());
    }

    protected Account adminLogin() throws Exception {
        JsonNode login = read(send(post("/api/users/login"), null,
                Map.of("email", "admin@test.local", "password", "AdminPass123")).andExpect(status().isOk()));
        return new Account(login.get("id").asLong(), "admin@test.local", login.get("token").asText());
    }

    /** Registers a mentor (price ₹1000/hour) and has the admin approve it. */
    protected Account approvedMentor() throws Exception {
        Account m = registerAndLogin("mentor", Map.of("skills", "Java, Spring", "pricePerHour", 1000));
        send(put("/api/mentors/" + m.id() + "/approval").param("approved", "true"), adminLogin().token(), null)
                .andExpect(status().isOk());
        return m;
    }

    protected long addSlot(Account mentor, LocalDateTime start, int minutes) throws Exception {
        var end = start.plusMinutes(minutes);
        JsonNode s = read(send(post("/api/slots/add/" + mentor.id()), mentor.token(), Map.of(
                "date", start.toLocalDate().toString(),
                "startTime", start.toLocalTime().withSecond(0).withNano(0).toString(),
                "endTime", end.toLocalTime().withSecond(0).withNano(0).toString()))
                .andExpect(status().isCreated()));
        return s.get("id").asLong();
    }

    /** A whole-minute start time N days ahead at 10:00, unique per call to avoid overlaps. */
    protected static LocalDateTime daysAhead(int days) {
        int minute = (SEQ.incrementAndGet() % 6) * 60;
        return LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata")).toLocalDate()
                .plusDays(days).atTime(6, 0).plusMinutes(minute);
    }
}
