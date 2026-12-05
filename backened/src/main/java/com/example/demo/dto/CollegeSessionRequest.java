package com.example.demo.dto;

public record CollegeSessionRequest(String topic, String scheduledDate, String scheduledTime,
                                    Integer durationMinutes, String sessionType, Integer maxStudents) {}
