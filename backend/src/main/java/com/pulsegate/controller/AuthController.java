package com.pulsegate.controller;

import com.pulsegate.model.User;
import com.pulsegate.repository.UserRepository;
import com.pulsegate.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final com.pulsegate.service.SessionService sessions;

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> req) {
        String email = req.getOrDefault("email", "").trim().toLowerCase(java.util.Locale.ROOT);
        String password = req.getOrDefault("password", "");
        String name = req.getOrDefault("fullName", "").trim();
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || email.length() > 254 || name.isBlank() || name.length() > 100 || password.length() < 8 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) return ResponseEntity.badRequest().body(Map.of("error", "Valid email, name and password (8–72 bytes) required"));
        if (userRepo.findByEmail(email).isPresent()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Email already registered"));
        }
        User user = User.builder()
                .fullName(name)
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .build();
        userRepo.save(user);

        return ResponseEntity.ok(sessions.create(user));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> req) {
        User user = userRepo.findByEmail(req.getOrDefault("email", "").trim().toLowerCase(java.util.Locale.ROOT)).orElse(null);
        if (user == null || !passwordEncoder.matches(req.getOrDefault("password", ""), user.getPasswordHash())) {
            return ResponseEntity.status(401).body(Map.of("error", "Invalid email or password"));
        }
        return ResponseEntity.ok(sessions.create(user));
    }
    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@RequestBody Map<String,String> req) {
        var result=sessions.refresh(req.get("refreshToken"));
        if(result.isEmpty())return ResponseEntity.status(401).body(Map.of("error","Session expired"));
        return ResponseEntity.ok(result.get());
    }
    @PostMapping("/logout")
    public ResponseEntity<?> logout(@RequestBody Map<String,String> req) {
        sessions.revoke(req.get("refreshToken")); return ResponseEntity.ok(Map.of("message","Signed out"));
    }
}
