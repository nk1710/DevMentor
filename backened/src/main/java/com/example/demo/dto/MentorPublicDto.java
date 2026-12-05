package com.example.demo.dto;

import com.example.demo.entity.Mentor;

/** Public mentor profile: no email, phone or internal flags. */
public record MentorPublicDto(Long id, String name, String skills, String experience, String designation,
                              Double pricePerHour, Double rating, String bio, String location,
                              String profilePicture, String resumeUrl, String linkedinUrl, String githubUrl,
                              Integer totalSessions, Boolean isAvailable) {

    public static MentorPublicDto of(Mentor m) {
        return new MentorPublicDto(m.getId(), m.getName(), m.getSkills(), m.getExperience(), m.getDesignation(),
                m.getPricePerHour(), m.getRating(), m.getBio(), m.getLocation(), m.getProfilePicture(),
                m.getResumeUrl(), m.getLinkedinUrl(), m.getGithubUrl(),
                m.getTotalSessions() == null ? 0 : m.getTotalSessions(),
                !Boolean.FALSE.equals(m.getIsAvailable()));
    }
}
