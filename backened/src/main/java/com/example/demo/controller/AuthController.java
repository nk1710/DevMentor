package com.example.demo.controller;

import com.example.demo.dto.AuthRequests;
import com.example.demo.service.AccountService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Password reset and email verification. Responses never reveal whether an email is registered. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AccountService accounts;

    public AuthController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/forgot-password")
    public Map<String, String> forgot(@RequestBody AuthRequests.EmailAndRole req) {
        accounts.requestPasswordReset(req.email(), req.role());
        return Map.of("message", "If an account exists for this email, a reset link has been sent.");
    }

    @PostMapping("/reset-password")
    public Map<String, String> reset(@RequestBody AuthRequests.ResetPassword req) {
        accounts.resetPassword(req.token(), req.password());
        return Map.of("message", "Password updated. You can now log in.");
    }

    @PostMapping("/verify-email")
    public Map<String, String> verify(@RequestBody AuthRequests.Token req) {
        accounts.verifyEmail(req.token());
        return Map.of("message", "Email verified. You can now log in.");
    }

    @PostMapping("/resend-verification")
    public Map<String, String> resend(@RequestBody AuthRequests.EmailAndRole req) {
        accounts.resendVerification(req.email(), req.role());
        return Map.of("message", "If the account exists and is not verified, a new link has been sent.");
    }
}
