package com.example.demo.dto;

/** Registration payloads. Only these fields can be set by the client (no id, role, rating, plan, ...). */
public final class RegisterRequests {
    private RegisterRequests() {}

    public record User(String name, String email, String password) {}

    public record Mentor(String name, String email, String password, String skills,
                         String experience, String designation, Double pricePerHour) {}

    public record College(String name, String email, String password, String phone,
                          String city, String address, String contactPerson) {}
}
