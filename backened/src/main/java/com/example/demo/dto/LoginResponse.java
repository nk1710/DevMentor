package com.example.demo.dto;

public record LoginResponse(Long id, String name, String email, String role, String token, long expiresInMs) {}
