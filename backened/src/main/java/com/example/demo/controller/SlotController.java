package com.example.demo.controller;

import com.example.demo.common.ApiException;
import com.example.demo.dto.SlotRequest;
import com.example.demo.entity.Slot;
import com.example.demo.security.AuthPrincipal;
import com.example.demo.service.SlotService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/slots")
public class SlotController {

    private final SlotService slots;

    public SlotController(SlotService slots) {
        this.slots = slots;
    }

    @PostMapping("/add/{mentorId}")
    public ResponseEntity<Slot> add(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long mentorId,
                                    @RequestBody SlotRequest req) {
        if (!me.is(AuthPrincipal.MENTOR, mentorId)) throw ApiException.forbidden();
        return ResponseEntity.status(201).body(slots.add(mentorId, req));
    }

    @GetMapping("/available/{mentorId}")
    public List<Slot> available(@PathVariable Long mentorId) {
        return slots.available(mentorId);
    }

    @GetMapping("/mine")
    public List<Slot> mine(@AuthenticationPrincipal AuthPrincipal me) {
        return slots.mine(me.id());
    }

    @DeleteMapping("/{slotId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthPrincipal me, @PathVariable Long slotId) {
        slots.delete(me.id(), slotId);
        return ResponseEntity.noContent().build();
    }
}
