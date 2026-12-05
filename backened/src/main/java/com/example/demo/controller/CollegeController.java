package com.example.demo.controller;

import com.example.demo.dto.*;
import com.example.demo.entity.College;
import com.example.demo.entity.CollegeSession;
import com.example.demo.security.AuthPrincipal;
import com.example.demo.service.AccountService;
import com.example.demo.service.CollegeService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/colleges")
public class CollegeController {

    private final AccountService accounts;
    private final CollegeService colleges;

    public CollegeController(AccountService accounts, CollegeService colleges) {
        this.accounts = accounts;
        this.colleges = colleges;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody RegisterRequests.College req) {
        College c = accounts.registerCollege(req);
        return ResponseEntity.status(201).body(Map.of("id", c.getId(), "name", c.getName(), "email", c.getEmail(),
                "emailVerified", c.isVerified()));
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return accounts.login(AuthPrincipal.COLLEGE, req.email(), req.password());
    }

    @GetMapping("/all")
    public List<Map<String, Object>> all() {
        return colleges.all();
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long id) {
        return colleges.get(me, id);
    }

    @PutMapping("/profile/{id}")
    public Map<String, Object> updateProfile(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long id,
                                             @RequestBody ProfileRequests.College req) {
        return colleges.updateProfile(me, id, req);
    }

    /** Admin: activate / change a plan after payment is received. */
    @PutMapping("/upgrade/{id}")
    public Map<String, Object> upgrade(@PathVariable Long id, @RequestParam String plan,
                                       @RequestParam(required = false) String expiry) {
        return colleges.setPlan(id, plan, expiry);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        colleges.delete(id);
        return Map.of("result", "DELETED");
    }

    @PostMapping("/{collegeId}/sessions/book/{mentorId}")
    public CollegeSession book(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long collegeId,
                               @PathVariable Long mentorId, @RequestBody CollegeSessionRequest req) {
        return colleges.book(me, collegeId, mentorId, req);
    }

    @GetMapping("/{collegeId}/sessions")
    public List<CollegeSession> sessions(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long collegeId) {
        return colleges.forCollege(me, collegeId);
    }

    @GetMapping("/sessions/all")
    public List<CollegeSession> allSessions() {
        return colleges.allSessions();
    }

    @PutMapping("/sessions/{sessionId}/status")
    public CollegeSession status(@PathVariable Long sessionId, @RequestParam String status) {
        return colleges.adminSetStatus(sessionId, status);
    }

    @PutMapping("/sessions/{sessionId}/questions")
    public CollegeSession questions(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long sessionId,
                                    @RequestBody TextRequest req) {
        return colleges.setQuestions(me, sessionId, req == null ? null : req.text());
    }

    @PutMapping("/sessions/{sessionId}/confirm")
    public CollegeSession confirm(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long sessionId) {
        return colleges.confirm(me, sessionId);
    }

    @PutMapping("/sessions/{sessionId}/cancel")
    public CollegeSession cancel(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long sessionId) {
        return colleges.cancel(me, sessionId);
    }

    @PutMapping("/sessions/{sessionId}/complete")
    public CollegeSession complete(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long sessionId) {
        return colleges.complete(me, sessionId);
    }
}
