package com.example.demo;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Each test replays an attack found in the pre-launch audit. */
class SecurityRegressionTest extends IntegrationTestBase {

    @Test
    void noHardcodedDefaultAdmin() throws Exception {
        send(post("/api/users/login"), null, Map.of("email", "admin@devmentor.in", "password", "admin123"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tamperedOrNonCanonicalTokensAreRejected() throws Exception {
        Account u = student();
        send(get("/api/bookings/user"), u.token(), null).andExpect(status().isOk());
        send(get("/api/bookings/user"), u.token() + "x", null).andExpect(status().isUnauthorized());
        String t = u.token();
        String flipped = t.substring(0, t.length() - 5) + (t.charAt(t.length() - 5) == 'A' ? 'B' : 'A') + t.substring(t.length() - 4);
        send(get("/api/bookings/user"), flipped, null).andExpect(status().isUnauthorized());
    }

    @Test
    void contactFormValidatesInput() throws Exception {
        send(post("/api/contact"), null, Map.of("name", "Q", "email", "q@x.com", "subject", "Hi", "message", "Hello there, testing."))
                .andExpect(status().isOk());
        send(post("/api/contact"), null, Map.of("name", "Q", "email", "not-an-email", "subject", "Hi", "message", "Hello there"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cannotBookWithoutPaying() throws Exception {
        Account u = student();
        send(post("/api/bookings/create"), u.token(), Map.of("mentorId", 1, "slotId", 1))
                .andExpect(status().isNotFound());
    }

    @Test
    void emailCannotBeReusedAcrossAccountTypes() throws Exception {
        Account mentor = approvedMentor();
        send(post("/api/users/register"), null, Map.of("name", "Evil", "email", mentor.email(), "password", PASSWORD))
                .andExpect(status().isConflict());
        send(post("/api/colleges/register"), null, Map.of("name", "Evil", "email", mentor.email().toUpperCase(), "password", PASSWORD))
                .andExpect(status().isConflict());
    }

    @Test
    void ownershipUsesIdAndRoleNotJustEmail() throws Exception {
        Account mentor = approvedMentor();
        Account other = student();
        send(put("/api/mentors/profile/" + mentor.id()), other.token(), Map.of("bio", "HACKED"))
                .andExpect(status().isForbidden());
        send(post("/api/slots/add/" + mentor.id()), other.token(),
                Map.of("date", "2099-01-01", "startTime", "10:00", "endTime", "11:00"))
                .andExpect(status().isForbidden());
    }

    @Test
    void registrationIgnoresIdRoleAndRating() throws Exception {
        Account victim = approvedMentor();
        JsonNode created = read(send(post("/api/mentors/register"), null, Map.of(
                "id", victim.id(), "name", "Attacker", "email", uniqueEmail("attacker"), "password", PASSWORD,
                "skills", "x", "pricePerHour", 100, "rating", 5, "totalSessions", 9999, "approved", true, "role", "ADMIN"))
                .andExpect(status().isCreated()));
        assertThat(created.get("id").asLong()).isNotEqualTo(victim.id());
        assertThat(created.get("rating")).isNull();
        assertThat(created.get("totalSessions").asInt()).isZero();
        assertThat(created.get("approved").asBoolean()).isFalse();
        assertThat(created.get("role").asText()).isEqualTo("MENTOR");
        // victim still logs in with their own credentials
        send(post("/api/mentors/login"), null, Map.of("email", victim.email(), "password", PASSWORD))
                .andExpect(status().isOk());

        JsonNode user = read(send(post("/api/users/register"), null, Map.of(
                "name", "x", "email", uniqueEmail("u"), "password", PASSWORD, "role", "ADMIN")).andExpect(status().isCreated()));
        assertThat(user.get("role").asText()).isEqualTo("USER");
        assertThat(user.has("password")).isFalse();
    }

    @Test
    void noIdorOnUsersOrMentorBookings() throws Exception {
        Account a = student();
        Account b = student();
        Account mentor = approvedMentor();
        send(get("/api/users/" + b.id()), a.token(), null).andExpect(status().isForbidden());
        send(get("/api/users/" + a.id()), a.token(), null).andExpect(status().isOk());
        send(get("/api/bookings/mentor/" + mentor.id()), a.token(), null).andExpect(status().isForbidden());
        send(get("/api/bookings/mentor/" + mentor.id()), mentor.token(), null).andExpect(status().isOk());
    }

    @Test
    void publicMentorDataHasNoPiiAndHidesUnapproved() throws Exception {
        Account approved = approvedMentor();
        Account pending = registerAndLogin("mentor", Map.of("skills", "Go", "pricePerHour", 500));
        JsonNode list = read(send(get("/api/mentors/all"), null, null).andExpect(status().isOk()));
        boolean sawApproved = false;
        for (JsonNode m : list) {
            assertThat(m.has("email")).isFalse();
            assertThat(m.has("phone")).isFalse();
            assertThat(m.get("id").asLong()).isNotEqualTo(pending.id());
            if (m.get("id").asLong() == approved.id()) sawApproved = true;
        }
        assertThat(sawApproved).isTrue();
        send(get("/api/mentors/" + pending.id()), null, null).andExpect(status().isNotFound());
        send(get("/api/mentors/" + pending.id()), pending.token(), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(pending.email()));
    }

    @Test
    void collegeCannotSelfActivatePlanAndListsSessionsWithout500() throws Exception {
        Account college = registerAndLogin("college", Map.of());
        send(post("/api/colleges/" + college.id() + "/payment/success").param("plan", "ENTERPRISE").param("paymentId", "fake"),
                college.token(), null).andExpect(status().isNotFound());
        send(put("/api/colleges/upgrade/" + college.id()).param("plan", "ENTERPRISE").param("expiry", "2099-01-01"),
                college.token(), null).andExpect(status().isForbidden());

        Account mentor = approvedMentor();
        Map<String, Object> session = Map.of("topic", "DSA", "scheduledDate", daysAhead(5).toLocalDate().toString(),
                "scheduledTime", "15:00", "maxStudents", 40);
        send(post("/api/colleges/" + college.id() + "/sessions/book/" + mentor.id()), college.token(), session)
                .andExpect(status().isConflict());

        Account admin = adminLogin();
        send(put("/api/colleges/upgrade/" + college.id()).param("plan", "BASIC").param("expiry", "2099-01-01"),
                admin.token(), null).andExpect(status().isOk()).andExpect(jsonPath("$.planActive").value(true));
        JsonNode booked = read(send(post("/api/colleges/" + college.id() + "/sessions/book/" + mentor.id()), college.token(), session)
                .andExpect(status().isOk()));
        long sessionId = booked.get("id").asLong();

        send(get("/api/colleges/" + college.id() + "/sessions"), college.token(), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].mentor.name").exists());
        send(get("/api/colleges/sessions/all"), admin.token(), null).andExpect(status().isOk());
        send(get("/api/mentors/" + mentor.id() + "/college-sessions"), mentor.token(), null).andExpect(status().isOk());

        // the college adds questions, the assigned mentor confirms (both used to be admin-only)
        send(put("/api/colleges/sessions/" + sessionId + "/questions"), college.token(), Map.of("text", "What is DP?"))
                .andExpect(status().isOk());
        Account otherMentor = approvedMentor();
        send(put("/api/colleges/sessions/" + sessionId + "/confirm"), otherMentor.token(), null).andExpect(status().isForbidden());
        send(put("/api/colleges/sessions/" + sessionId + "/confirm"), mentor.token(), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));

        // plan limit: student cap
        send(post("/api/colleges/" + college.id() + "/sessions/book/" + mentor.id()), college.token(),
                Map.of("topic", "Big", "scheduledDate", daysAhead(6).toLocalDate().toString(), "scheduledTime", "11:00", "maxStudents", 500))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownRouteIs404NotServerError() throws Exception {
        send(get("/api/no/such/route"), adminLogin().token(), null).andExpect(status().isNotFound());
    }

    @Test
    void loginLocksAfterRepeatedFailures() throws Exception {
        Account u = student();
        for (int i = 0; i < 5; i++) {
            send(post("/api/users/login"), null, Map.of("email", u.email(), "password", "wrongpass1"))
                    .andExpect(status().isUnauthorized());
        }
        send(post("/api/users/login"), null, Map.of("email", u.email(), "password", PASSWORD))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void rateLimitIgnoresSpoofedForwardedFor() throws Exception {
        int last = 0;
        for (int i = 0; i < 12; i++) {
            last = mvc.perform(post("/api/users/login").header("X-Forwarded-For", "10.0.0." + i)
                    .contentType("application/json").content(body(Map.of("email", "nobody@example.com", "password", "x"))))
                    .andReturn().getResponse().getStatus();
        }
        assertThat(last).isEqualTo(429);
    }

    @Test
    void deletedAccountTokenStopsWorking() throws Exception {
        Account u = student();
        send(delete("/api/users/" + u.id()), adminLogin().token(), null).andExpect(status().isOk());
        send(get("/api/bookings/user"), u.token(), null).andExpect(status().isUnauthorized());
    }

    @Test
    void weakPasswordsRejected() throws Exception {
        send(post("/api/users/register"), null, Map.of("name", "x", "email", uniqueEmail("w"), "password", "abc123"))
                .andExpect(status().isBadRequest());
        send(post("/api/users/register"), null, Map.of("name", "x", "email", uniqueEmail("w"), "password", "onlyletters"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void slotValidation() throws Exception {
        Account m = approvedMentor();
        var start = daysAhead(3);
        String d = start.toLocalDate().toString();
        send(post("/api/slots/add/" + m.id()), m.token(), Map.of("date", d, "startTime", "11:00", "endTime", "10:00"))
                .andExpect(status().isBadRequest());
        send(post("/api/slots/add/" + m.id()), m.token(), Map.of("date", "2020-01-01", "startTime", "10:00", "endTime", "11:00"))
                .andExpect(status().isBadRequest());
        send(post("/api/slots/add/" + m.id()), m.token(), Map.of("date", d, "startTime", "10:00", "endTime", "11:00"))
                .andExpect(status().isCreated());
        send(post("/api/slots/add/" + m.id()), m.token(), Map.of("date", d, "startTime", "10:30", "endTime", "11:30"))
                .andExpect(status().isConflict());
    }

    @Test
    void passwordResetFlowDoesNotRevealAccounts() throws Exception {
        send(post("/api/auth/forgot-password"), null, Map.of("email", "nobody@example.com", "role", "USER"))
                .andExpect(status().isOk());
        send(post("/api/auth/reset-password"), null, Map.of("token", "bogus", "password", "NewPassw0rd"))
                .andExpect(status().isBadRequest());
    }
}
