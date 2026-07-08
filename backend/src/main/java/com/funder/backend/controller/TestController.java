package com.funder.backend.controller;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
@CrossOrigin(origins = "http://localhost:5173") // <-- Dice a Spring di accettare chiamate da Vite
public class TestController {

    @GetMapping("/api/test")
    public Map<String, String> testEndpoint() {
        return Map.of(
                "status", "UP",
                "message", "Il backend di FUNder funziona alla grande!"
        );
    }
}