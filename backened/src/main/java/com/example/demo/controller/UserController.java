package com.example.demo.controller;

import com.example.demo.dto.LoginRequest;
import com.example.demo.dto.LoginResponse;
import com.example.demo.dto.ProfileRequests;
import com.example.demo.dto.RegisterRequests;
import com.example.demo.entity.User;
import com.example.demo.security.AuthPrincipal;
import com.example.demo.service.AccountService;
import com.example.demo.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final AccountService accounts;
    private final UserService users;

    public UserController(AccountService accounts, UserService users) {
        this.accounts = accounts;
        this.users = users;
    }

    @PostMapping("/register")
    public ResponseEntity<User> register(@RequestBody RegisterRequests.User req) {
        return ResponseEntity.status(201).body(accounts.registerUser(req));
    }

    /** Students and admins log in here. */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return accounts.login(AuthPrincipal.USER, req.email(), req.password());
    }

    @GetMapping("/{id}")
    public User get(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long id) {
        return users.get(me, id);
    }

    @GetMapping("/all")
    public List<User> all() {
        return users.all();
    }

    @PutMapping("/profile/{id}")
    public User updateProfile(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long id,
                              @RequestBody ProfileRequests.User req) {
        return users.updateProfile(me, id, req);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long id) {
        users.delete(me, id);
        return Map.of("result", "DELETED");
    }
}
