package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** No minimum length here: older accounts may have shorter passwords. */
public record LoginRequest(
        @NotBlank(message = "is required") @Size(max = 255) String email,
        @NotBlank(message = "is required") @Size(max = 128) String password) {}
