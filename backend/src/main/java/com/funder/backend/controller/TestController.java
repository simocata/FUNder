package com.funder.backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
public class TestController {

    @GetMapping("/api/test")
    public Map<String, String> testEndpoint() {
        return Map.of(
                "status", "UP",
                "message", "Il backend di FUNder funziona alla grande!"
        );
    }
}