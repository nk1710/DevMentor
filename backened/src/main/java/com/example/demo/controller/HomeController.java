package com.example.demo.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HomeController {

    @GetMapping("/")
    public Map<String, String> home() {
        return Map.of("service", "DevMentor API", "status", "UP");
    }

    @GetMapping("/api")
    public Map<String, String> apiInfo() {
        return Map.of("service", "DevMentor API", "version", "1.0.0");
    }

    @GetMapping("/health")
    public String health() {
        return "OK";
    }
}
