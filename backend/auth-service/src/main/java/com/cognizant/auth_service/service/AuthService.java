package com.cognizant.auth_service.service;

import com.cognizant.auth_service.dto.AuthRequest;
import com.cognizant.auth_service.dto.AuthResponse;
import com.cognizant.auth_service.entity.Role;
import com.cognizant.auth_service.entity.Users;
import com.cognizant.auth_service.repository.UserRepository;
import com.cognizant.auth_service.security.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    // In-memory OTP store — suitable for a single-node demo/mock system
    private final ConcurrentHashMap<String, String> otpStore = new ConcurrentHashMap<>();

    public String register(AuthRequest request){

        Users user = new Users();
        String username = request.getUsername().trim();

        if(userRepository.findByUsername(username).isPresent()){
            throw new RuntimeException("Username Already Exists");
        }
        String password = request.getPassword().trim();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));

        user.setRole(Role.PATIENT);
        userRepository.save(user);

        return "User registered successfully";
    }

    public AuthResponse login(AuthRequest request){
        String username = request.getUsername().trim();
        String password = request.getPassword().trim();
        Users user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

       //System.out.println("re" + request.getPassword() + "us" + user.getPassword());
        if(!passwordEncoder.matches(password, user.getPassword())){
            throw new RuntimeException("Invalid Credentials");
        }

        String token = jwtUtil.generateToken(user.getUsername(), user.getRole().name());
        return new AuthResponse(token);
    }

    // ── Forgot-password: step 1 — request OTP ────────────────────────────────
    public Map<String, String> requestOtp(String username) {
        String u = username == null ? "" : username.trim();
        userRepository.findByUsername(u)
                .orElseThrow(() -> new RuntimeException("No account found for username: " + u));

        String otp = String.format("%06d", (int) (Math.random() * 1_000_000));
        otpStore.put(u, otp);

        System.out.println("\n============================================");
        System.out.println("  MedLab OTP | username: " + u);
        System.out.println("  Code: " + otp);
        System.out.println("============================================\n");

        return Map.of("message", "OTP generated. Check the server console for the code.");
    }

    // ── Forgot-password: step 2 — verify OTP only (no password change) ───────
    public Map<String, String> verifyOtp(String username, String otp) {
        String u = username == null ? "" : username.trim();
        String o = otp == null ? "" : otp.trim();

        String stored = otpStore.get(u);
        if (stored == null) {
            throw new RuntimeException("No OTP was requested for this username. Please request a new code.");
        }
        if (!stored.equals(o)) {
            throw new RuntimeException("Incorrect code. Please try again.");
        }
        return Map.of("message", "Code verified.");
    }

    // ── Forgot-password: step 3 — reset password (OTP re-verified here too) ──
    public Map<String, String> resetPasswordWithOtp(String username, String otp, String newPassword) {
        String u   = username    == null ? "" : username.trim();
        String o   = otp         == null ? "" : otp.trim();
        String np  = newPassword == null ? "" : newPassword.trim();

        // Verify OTP is still valid
        String stored = otpStore.get(u);
        if (stored == null) {
            throw new RuntimeException("No OTP was requested for this username. Please start over.");
        }
        if (!stored.equals(o)) {
            throw new RuntimeException("Incorrect code. Please go back and re-enter the code.");
        }

        // Load user
        Users user = userRepository.findByUsername(u)
                .orElseThrow(() -> new RuntimeException("User not found."));

        // Validate new password
        if (np.length() < 6) {
            throw new RuntimeException("Password must be at least 6 characters.");
        }
        if (passwordEncoder.matches(np, user.getPassword())) {
            throw new RuntimeException("New password must be different from your current password.");
        }

        // Save and clear OTP
        user.setPassword(passwordEncoder.encode(np));
        userRepository.save(user);
        otpStore.remove(u);

        return Map.of("message", "Password reset successfully. You can now log in with your new password.");
    }
}
