package com.example.demo.common;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/** Central validation / normalization for user supplied text. Output is escaped by React, so text is stored raw. */
public final class InputRules {

    private InputRules() {}

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9+_.%-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^[+0-9 ()-]{6,20}$");
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\n\\t]]");

    public static String email(String email) {
        if (email == null) throw ApiException.badRequest("Email is required");
        String e = email.trim().toLowerCase(Locale.ROOT);
        if (e.length() > 255 || !EMAIL.matcher(e).matches()) throw ApiException.badRequest("Invalid email format");
        return e;
    }

    /** 8-72 characters (bcrypt limit), at least one letter and one digit. */
    public static String password(String password) {
        if (password == null || password.length() < 8) {
            throw ApiException.badRequest("Password must be at least 8 characters");
        }
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw ApiException.badRequest("Password must be at most 72 characters");
        }
        if (!password.matches(".*[A-Za-z].*") || !password.matches(".*[0-9].*")) {
            throw ApiException.badRequest("Password must contain at least one letter and one number");
        }
        return password;
    }

    /** Trims, strips control characters, enforces max length. null/blank -> null. */
    public static String text(String value, int max, String field) {
        if (value == null) return null;
        String v = CONTROL.matcher(value).replaceAll("").trim();
        if (v.isEmpty()) return null;
        if (v.length() > max) throw ApiException.badRequest(field + " must be at most " + max + " characters");
        return v;
    }

    public static String requiredText(String value, int max, String field) {
        String v = text(value, max, field);
        if (v == null) throw ApiException.badRequest(field + " is required");
        return v;
    }

    public static String phone(String value) {
        String v = text(value, 20, "Phone");
        if (v != null && !PHONE.matcher(v).matches()) throw ApiException.badRequest("Invalid phone number");
        return v;
    }

    /** Only absolute http(s) URLs are accepted. */
    public static String url(String value, String field) {
        String v = text(value, 500, field);
        if (v == null) return null;
        try {
            URI uri = new URI(v);
            String scheme = uri.getScheme();
            if (uri.getHost() == null || scheme == null
                    || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))) {
                throw ApiException.badRequest(field + " must be a valid http(s) URL");
            }
            return v;
        } catch (java.net.URISyntaxException e) {
            throw ApiException.badRequest(field + " must be a valid http(s) URL");
        }
    }

    /** Resume links may be our own uploaded file path or an external http(s) URL. */
    public static String resumeUrl(String value) {
        String v = text(value, 500, "Resume URL");
        if (v == null) return null;
        if (v.matches("^/api/files/(resume|profile)/[a-f0-9]{32}\\.(pdf|jpg|jpeg|png|webp)$")) return v;
        return url(v, "Resume URL");
    }

    public static Double price(Double value) {
        if (value == null) return null;
        if (value.isNaN() || value < 1 || value > 100000) {
            throw ApiException.badRequest("Price per hour must be between 1 and 100000");
        }
        return Math.round(value * 100.0) / 100.0;
    }
}
