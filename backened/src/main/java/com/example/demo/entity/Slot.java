package com.example.demo.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "slots", indexes = {
    @Index(name = "idx_slot_mentor_booked", columnList = "mentor_id, booked"),
    @Index(name = "idx_slot_date", columnList = "date")
})
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class Slot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @JsonIgnore
    private Long version;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mentor_id")
    @JsonIgnore
    private Mentor mentor;

    /** yyyy-MM-dd */
    private String date;
    /** HH:mm */
    private String startTime;
    /** HH:mm */
    private String endTime;
    private boolean booked;

    /** Temporary hold while a user completes payment. */
    @JsonIgnore
    private Long holdUserId;
    @JsonIgnore
    private LocalDateTime holdExpiresAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Mentor getMentor() { return mentor; }
    /** Reading the id of a lazy proxy does not trigger loading. */
    @com.fasterxml.jackson.annotation.JsonProperty("mentorId")
    public Long getMentorId() { return mentor == null ? null : mentor.getId(); }
    public void setMentor(Mentor mentor) { this.mentor = mentor; }
    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }
    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }
    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }
    public boolean isBooked() { return booked; }
    public void setBooked(boolean booked) { this.booked = booked; }
    public Long getHoldUserId() { return holdUserId; }
    public void setHoldUserId(Long holdUserId) { this.holdUserId = holdUserId; }
    public LocalDateTime getHoldExpiresAt() { return holdExpiresAt; }
    public void setHoldExpiresAt(LocalDateTime holdExpiresAt) { this.holdExpiresAt = holdExpiresAt; }
}
