package com.example.demo.security;

import java.security.Principal;

/** The authenticated account, taken from a verified JWT and checked against the database. */
public record AuthPrincipal(Long id, String email, String role) implements Principal {

    public static final String USER = "USER";
    public static final String MENTOR = "MENTOR";
    public static final String COLLEGE = "COLLEGE";
    public static final String ADMIN = "ADMIN";

    @Override
    public String getName() { return email; }

    public boolean isAdmin() { return ADMIN.equals(role); }
    public boolean isUser() { return USER.equals(role); }
    public boolean isMentor() { return MENTOR.equals(role); }
    public boolean isCollege() { return COLLEGE.equals(role); }

    /** True for the given mentor/college/user account (same role and id) or an admin. */
    public boolean is(String role, Long id) {
        return this.role.equals(role) && this.id.equals(id);
    }
}
