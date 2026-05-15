package com.cognizant.auth_service.controller;

import com.cognizant.auth_service.dto.AuthRequest;
import com.cognizant.auth_service.dto.AuthResponse;
import com.cognizant.auth_service.dto.OtpRequest;
import com.cognizant.auth_service.dto.OtpVerifyRequest;
import com.cognizant.auth_service.dto.OtpResetRequest;
import com.cognizant.auth_service.entity.Role;
import com.cognizant.auth_service.repository.UserRepository;
import com.cognizant.auth_service.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @PostMapping("/register")
    public String register(@Valid @RequestBody AuthRequest request){
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@RequestBody AuthRequest request){
        return authService.login(request);
    }

    // ── Forgot-password endpoints (all public — no JWT required) ─────────────

    /**
     * Internal endpoint — used by notification-service to get all PATIENT usernames for broadcast.
     * Covered by /auth/** permitAll() — no JWT required.
     */
    @GetMapping("/internal/patients")
    public List<String> getPatientUsernames() {
        return userRepository.findByRole(Role.PATIENT)
                .stream()
                .map(u -> u.getUsername())
                .collect(Collectors.toList());
    }

    /** Step 1: generate OTP and print to server console */
    @PostMapping("/otp/request")
    public ResponseEntity<Map<String, String>> requestOtp(@RequestBody OtpRequest request) {
        return ResponseEntity.ok(authService.requestOtp(request.getUsername()));
    }

    /** Step 2: verify the 6-digit code */
    @PostMapping("/otp/verify")
    public ResponseEntity<Map<String, String>> verifyOtp(@RequestBody OtpVerifyRequest request) {
        return ResponseEntity.ok(authService.verifyOtp(request.getUsername(), request.getOtp()));
    }

    /** Step 3: reset password (OTP re-verified server-side) */
    @PostMapping("/otp/reset")
    public ResponseEntity<Map<String, String>> resetWithOtp(@RequestBody OtpResetRequest request) {
        return ResponseEntity.ok(
                authService.resetPasswordWithOtp(request.getUsername(), request.getOtp(), request.getNewPassword()));
    }
}
