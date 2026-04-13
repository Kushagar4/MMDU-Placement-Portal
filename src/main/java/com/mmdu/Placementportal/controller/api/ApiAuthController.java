package com.mmdu.Placementportal.controller.api;

import com.mmdu.Placementportal.model.*;
import com.mmdu.Placementportal.repository.*;
import com.mmdu.Placementportal.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.*;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import com.mmdu.Placementportal.security.JwtUtil;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class ApiAuthController {

    private final AuthenticationManager authManager;
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        try {
            authManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            body.get("username"), body.get("password")));

            User user = userRepository
                    .findByUsername(body.get("username")).orElseThrow();

            String token = jwtUtil.generateToken(user.getUsername(),
                    user.getRole().name());

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Login successful",
                    "data", Map.of(
                            "token",      token,
                            "role",       user.getRole().name(),
                            "username",   user.getUsername(),
                            "firstLogin", user.isFirstLogin(),
                            "name",       user.getName() != null ? user.getName() : ""
                    )
            ));
        } catch (BadCredentialsException e) {
            return ResponseEntity.status(401).body(Map.of(
                    "success", false,
                    "message", "Invalid username or password"
            ));
        }
    }
}