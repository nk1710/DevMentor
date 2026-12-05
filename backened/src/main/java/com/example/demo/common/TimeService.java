package com.example.demo.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.*;
import java.time.format.DateTimeParseException;

/** All scheduling happens in one configured business time zone (default Asia/Kolkata). */
@Component
public class TimeService {

    private final ZoneId zone;
    private Clock clock;

    public TimeService(@Value("${app.timezone:Asia/Kolkata}") String zone) {
        this.zone = ZoneId.of(zone);
        this.clock = Clock.system(this.zone);
    }

    /** For tests. */
    public void setClock(Clock clock) { this.clock = clock.withZone(zone); }

    public ZoneId zone() { return zone; }

    public LocalDateTime now() { return LocalDateTime.now(clock); }

    public LocalDate today() { return LocalDate.now(clock); }

    public static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException | NullPointerException e) {
            throw ApiException.badRequest("Invalid date. Use YYYY-MM-DD");
        }
    }

    public static LocalTime parseTime(String value) {
        try {
            return LocalTime.parse(value);
        } catch (DateTimeParseException | NullPointerException e) {
            throw ApiException.badRequest("Invalid time. Use HH:mm");
        }
    }

    public static LocalDateTime at(String date, String time) {
        return LocalDateTime.of(parseDate(date), parseTime(time));
    }
}
