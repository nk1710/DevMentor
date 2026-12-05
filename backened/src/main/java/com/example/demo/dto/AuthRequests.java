package com.example.demo.dto;

public final class AuthRequests {
    private AuthRequests() {}

    /** role: USER, MENTOR or COLLEGE (admins reset as USER). */
    public record EmailAndRole(String email, String role) {}

    public record ResetPassword(String token, String password) {}

    public record Token(String token) {}
}
