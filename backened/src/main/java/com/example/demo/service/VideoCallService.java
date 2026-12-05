package com.example.demo.service;

import com.example.demo.common.ApiException;
import com.example.demo.common.TimeService;
import com.example.demo.entity.Booking;
import com.example.demo.entity.CollegeSession;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.CollegeSessionRepository;
import com.example.demo.security.AuthPrincipal;
import io.agora.media.RtcTokenBuilder2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Issues short-lived Agora RTC tokens. A token is only issued to a participant of the
 * booking / college session that owns the room, and only inside the join window.
 * Requires the App Certificate to be enabled in the Agora console, which makes
 * token-less joins impossible.
 */
@Service
public class VideoCallService {

    /** Distinct UID ranges per account type, so a user and a mentor never share an Agora UID. */
    private static final int USER_UID_BASE = 100_000_000;
    private static final int MENTOR_UID_BASE = 200_000_000;
    private static final int COLLEGE_UID_BASE = 300_000_000;

    private final BookingRepository bookings;
    private final CollegeSessionRepository collegeSessions;
    private final TimeService time;
    private final String appId;
    private final String certificate;
    private final int joinBefore;
    private final int joinAfter;

    public VideoCallService(BookingRepository bookings, CollegeSessionRepository collegeSessions, TimeService time,
                            @Value("${agora.app-id:}") String appId,
                            @Value("${agora.app-certificate:}") String certificate,
                            @Value("${app.call.join-before-minutes:15}") int joinBefore,
                            @Value("${app.call.join-after-minutes:30}") int joinAfter) {
        this.bookings = bookings;
        this.collegeSessions = collegeSessions;
        this.time = time;
        this.appId = appId;
        this.certificate = certificate;
        this.joinBefore = joinBefore;
        this.joinAfter = joinAfter;
    }

    static int uidFor(AuthPrincipal me) {
        long base = switch (me.role()) {
            case AuthPrincipal.USER -> USER_UID_BASE;
            case AuthPrincipal.MENTOR -> MENTOR_UID_BASE;
            case AuthPrincipal.COLLEGE -> COLLEGE_UID_BASE;
            default -> throw ApiException.forbidden();
        };
        if (me.id() >= 100_000_000L) throw new IllegalStateException("Account id out of UID range");
        return (int) (base + me.id());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> token(AuthPrincipal me, String roomId) {
        if (appId.isBlank() || certificate.isBlank()) {
            throw ApiException.unavailable("Video calls are not configured yet. Please contact support.");
        }
        if (roomId == null || !roomId.matches("^(dm|cs)-[A-Za-z0-9-]{8,40}$")) throw ApiException.notFound("Call not found");

        LocalDateTime start;
        LocalDateTime end;
        String title;
        String otherName;

        var booking = bookings.findByRoomId(roomId).stream().findFirst();
        if (booking.isPresent()) {
            Booking b = booking.get();
            boolean student = me.isUser() && b.getUser().getId().equals(me.id());
            boolean mentor = me.is(AuthPrincipal.MENTOR, b.getMentor().getId());
            if (!student && !mentor) throw ApiException.forbidden();
            if (!Booking.CONFIRMED.equals(b.getStatus())) throw ApiException.conflict("This session is " + b.getStatus().toLowerCase());
            start = SlotService.start(b.getSlot());
            end = SlotService.end(b.getSlot());
            title = "1:1 session";
            otherName = student ? b.getMentor().getName() : b.getUser().getName();
        } else {
            CollegeSession s = collegeSessions.findByRoomId(roomId).stream().findFirst()
                    .orElseThrow(() -> ApiException.notFound("Call not found"));
            boolean college = me.is(AuthPrincipal.COLLEGE, s.getCollege().getId());
            boolean mentor = me.is(AuthPrincipal.MENTOR, s.getMentor().getId());
            if (!college && !mentor) throw ApiException.forbidden();
            if (!CollegeSession.CONFIRMED.equals(s.getStatus())) throw ApiException.conflict("This session is " + s.getStatus().toLowerCase());
            LocalDateTime[] w = CollegeService.window(s);
            start = w[0];
            end = w[1];
            title = s.getTopic();
            otherName = college ? s.getMentor().getName() : s.getCollege().getName();
        }

        LocalDateTime now = time.now();
        LocalDateTime opens = start.minusMinutes(joinBefore);
        LocalDateTime closes = end.plusMinutes(joinAfter);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");
        if (now.isBefore(opens)) {
            throw ApiException.conflict("The call opens at " + opens.format(fmt) + " (" + joinBefore + " minutes before the start).");
        }
        if (now.isAfter(closes)) throw ApiException.conflict("This session has ended.");

        int ttl = (int) Math.min(Math.max(Duration.between(now, closes).getSeconds(), 600), 24 * 3600);
        int uid = uidFor(me);
        String token = new RtcTokenBuilder2().buildTokenWithUid(
                appId, certificate, roomId, uid, RtcTokenBuilder2.Role.ROLE_PUBLISHER, ttl, ttl);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("appId", appId);
        res.put("channelName", roomId);
        res.put("uid", uid);
        res.put("token", token);
        res.put("expiresInSeconds", ttl);
        res.put("title", title);
        res.put("otherParticipant", otherName);
        res.put("startsAt", start.toString());
        res.put("endsAt", end.toString());
        return res;
    }
}
