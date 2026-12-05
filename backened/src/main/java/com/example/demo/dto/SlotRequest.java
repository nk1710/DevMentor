package com.example.demo.dto;

/** date yyyy-MM-dd, times HH:mm, interpreted in the app time zone. */
public record SlotRequest(String date, String startTime, String endTime) {}
