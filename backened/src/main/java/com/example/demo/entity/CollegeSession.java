package com.example.demo.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "college_sessions", indexes = {
    @Index(name = "idx_cs_college", columnList = "college_id"),
    @Index(name = "idx_cs_mentor", columnList = "mentor_id"),
    @Index(name = "idx_cs_status", columnList = "status")
})
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class CollegeSession {

    public static final String PENDING = "PENDING";
    public static final String CONFIRMED = "CONFIRMED";
    public static final String COMPLETED = "COMPLETED";
    public static final String CANCELLED = "CANCELLED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "college_id")
    @JsonIgnoreProperties({"password", "plan", "isActive", "subscriptionExpiry", "emailVerified",
            "createdAt", "hibernateLazyInitializer", "handler"})
    private College college;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mentor_id")
    @JsonIgnoreProperties({"password", "phone", "approved", "emailVerified", "createdAt",
            "hibernateLazyInitializer", "handler"})
    private Mentor mentor;

    @Column(length = 200)
    private String topic;
    /** yyyy-MM-dd */
    private String scheduledDate;
    /** HH:mm */
    private String scheduledTime;
    private Integer durationMinutes;
    private String status;
    @Column(length = 50)
    private String sessionType;
    private Integer maxStudents;
    private String roomId;
    @Column(length = 2000)
    private String questions;
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public College getCollege() { return college; }
    public void setCollege(College college) { this.college = college; }
    public Mentor getMentor() { return mentor; }
    public void setMentor(Mentor mentor) { this.mentor = mentor; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public String getScheduledDate() { return scheduledDate; }
    public void setScheduledDate(String d) { this.scheduledDate = d; }
    public String getScheduledTime() { return scheduledTime; }
    public void setScheduledTime(String t) { this.scheduledTime = t; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSessionType() { return sessionType; }
    public void setSessionType(String s) { this.sessionType = s; }
    public Integer getMaxStudents() { return maxStudents; }
    public void setMaxStudents(Integer m) { this.maxStudents = m; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getQuestions() { return questions; }
    public void setQuestions(String q) { this.questions = q; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
