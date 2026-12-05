package com.example.demo.dto;

/** Profile update payloads. Null fields are left unchanged; empty strings clear the field. */
public final class ProfileRequests {
    private ProfileRequests() {}

    public record User(String name, String bio, String skills, String location, String phone,
                       String linkedinUrl, String githubUrl, String resumeUrl) {}

    public record Mentor(String name, String bio, String skills, String location, String phone,
                         String linkedinUrl, String githubUrl, String resumeUrl,
                         String designation, String experience, Double pricePerHour, Boolean isAvailable) {}

    public record College(String name, String phone, String address, String city, String contactPerson) {}
}
