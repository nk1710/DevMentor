package com.example.demo.controller;

import com.example.demo.dto.*;
import com.example.demo.entity.CollegeSession;
import com.example.demo.entity.Mentor;
import com.example.demo.security.AuthPrincipal;
import com.example.demo.service.AccountService;
import com.example.demo.service.CollegeService;
import com.example.demo.service.MentorService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/mentors")
public class MentorController {

    private final AccountService accounts;
    private final MentorService mentors;
    private final CollegeService colleges;

    public MentorController(AccountService accounts, MentorService mentors, CollegeService colleges) {
        this.accounts = accounts;
        this.mentors = mentors;
        this.colleges = colleges;
    }

    @PostMapping("/register")
    public ResponseEntity<Mentor> register(@RequestBody RegisterRequests.Mentor req) {
        return ResponseEntity.status(201).body(accounts.registerMentor(req));
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return accounts.login(AuthPrincipal.MENTOR, req.email(), req.password());
    }

    @GetMapping("/all")
    public List<MentorPublicDto> all() {
        return mentors.publicList(null);
    }

    @GetMapping("/search")
    public List<MentorPublicDto> search(@RequestParam(defaultValue = "") String skill) {
        return mentors.publicList(skill);
    }

    @GetMapping("/admin/all")
    public List<Mentor> adminAll() {
        return mentors.adminList();
    }

    @GetMapping("/{id}")
    public Object get(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long id) {
        return mentors.get(me, id);
    }

    @GetMapping("/{id}/college-sessions")
    public List<CollegeSession> collegeSessions(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long id) {
        return colleges.forMentor(me, id);
    }

    @PutMapping("/profile/{id}")
    public Mentor updateProfile(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long id,
                                @RequestBody ProfileRequests.Mentor req) {
        return mentors.updateProfile(me, id, req);
    }

    @PutMapping("/{id}/approval")
    public Mentor approval(@PathVariable Long id, @RequestParam boolean approved) {
        return mentors.setApproval(id, approved);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        return Map.of("result", mentors.delete(id));
    }
}
