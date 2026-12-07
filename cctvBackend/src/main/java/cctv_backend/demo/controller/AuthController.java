package cctv_backend.demo.controller;

import cctv_backend.demo.dto.LoginRequest;
import cctv_backend.demo.dto.RegisterRequest;
import cctv_backend.demo.entity.User;
import cctv_backend.demo.security.JwtUtil;
import cctv_backend.demo.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService service;
    private final JwtUtil jwtUtil;

    public AuthController(UserService service, JwtUtil jwtUtil) {
        this.service = service;
        this.jwtUtil = jwtUtil;
    }

    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody RegisterRequest request) {
        User user = service.register(request);
        return Map.of("id", user.getId(), "name", user.getName(), "email", user.getEmail());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        return service.authenticate(request.email(), request.password())
                .<ResponseEntity<?>>map(user -> ResponseEntity.ok(Map.of(
                        "token", jwtUtil.generate(user.getId(), user.getEmail()),
                        "user", Map.of("id", user.getId(), "name", user.getName(), "email", user.getEmail()))))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Invalid credentials")));
    }
} 
