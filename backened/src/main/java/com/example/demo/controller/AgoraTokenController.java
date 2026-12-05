package com.example.demo.controller;

import com.example.demo.security.AuthPrincipal;
import com.example.demo.service.VideoCallService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/agora")
public class AgoraTokenController {

    private final VideoCallService video;

    public AgoraTokenController(VideoCallService video) {
        this.video = video;
    }

    /** Returns appId, channel, uid and a short-lived token for a participant of the call. */
    @GetMapping("/token")
    public Map<String, Object> token(@AuthenticationPrincipal AuthPrincipal me, @RequestParam String channelName) {
        return video.token(me, channelName);
    }

    @GetMapping("/health")
    public String health() {
        return "OK";
    }
}
