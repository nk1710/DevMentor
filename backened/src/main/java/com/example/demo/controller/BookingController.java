package com.example.demo.controller;

import com.example.demo.dto.TextRequest;
import com.example.demo.entity.Booking;
import com.example.demo.security.AuthPrincipal;
import com.example.demo.service.BookingService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Bookings are created only by a verified payment (see PaymentController). */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookings;

    public BookingController(BookingService bookings) {
        this.bookings = bookings;
    }

    @GetMapping("/user")
    public List<Booking> mine(@AuthenticationPrincipal AuthPrincipal me) {
        return bookings.forUser(me.id());
    }

    @GetMapping("/mentor/{mentorId}")
    public List<Booking> forMentor(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long mentorId) {
        return bookings.forMentor(me, mentorId);
    }

    @GetMapping("/all")
    public List<Booking> all() {
        return bookings.all();
    }

    @PutMapping("/{bookingId}/cancel")
    public Booking cancel(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long bookingId,
                          @RequestBody(required = false) TextRequest req) {
        return bookings.cancel(me, bookingId, req == null ? null : req.text());
    }

    @PutMapping("/{bookingId}/complete")
    public Booking complete(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long bookingId) {
        return bookings.complete(me, bookingId);
    }

    @PutMapping("/status/{bookingId}")
    public Booking status(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long bookingId,
                          @RequestParam String status) {
        return bookings.adminSetStatus(me, bookingId, status);
    }
}
