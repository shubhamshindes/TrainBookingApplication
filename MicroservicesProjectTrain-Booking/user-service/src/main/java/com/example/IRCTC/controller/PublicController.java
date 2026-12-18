package com.example.IRCTC.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.IRCTC.entity.User;
import com.example.IRCTC.dto.UserRequestDto;
import com.example.IRCTC.dto.AdminBootstrapRequestDto;
import com.example.IRCTC.dto.PasswordResetRequestDto;
import com.example.IRCTC.dto.PasswordResetCompleteDto;
import com.example.IRCTC.service.PasswordResetService;
import com.example.IRCTC.service.EmailDeliveryUnavailableException;
import com.example.IRCTC.service.UserService;
import com.example.IRCTC.service.UserDetailsServiceImpl;
import com.example.IRCTC.utils.JwtUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/public")
public class PublicController {

    @Autowired
    private AuthenticationManager authenticationManager;
    
    @Autowired
    private UserDetailsServiceImpl userDetailsService;
    
    @Autowired
    private UserService userService;

    @Autowired
    private PasswordResetService passwordResetService;

    @Autowired
    private JwtUtil jwtUtil;

    @GetMapping("/health-check")
    public String healthCheck() {
        return "Ok";
    }

    @GetMapping("/admin-bootstrap/status")
    public ResponseEntity<Map<String, Boolean>> adminBootstrapStatus() {
        return ResponseEntity.ok(Map.of("available", userService.isAdminBootstrapAvailable()));
    }

    @PostMapping("/admin-bootstrap")
    public ResponseEntity<Map<String, Object>> bootstrapFirstAdmin(@RequestBody AdminBootstrapRequestDto request) {
        if (request == null || request.getUserName() == null || request.getUserName().trim().length() < 3
                || request.getEmail() == null || !request.getEmail().contains("@")
                || request.getPassword() == null || request.getPassword().length() < 12
                || request.getBootstrapToken() == null || request.getBootstrapToken().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Username, email, a 12-character password, and the setup key are required"));
        }

        User admin = new User();
        admin.setUserName(request.getUserName().trim());
        admin.setEmail(request.getEmail().trim());
        admin.setPassword(request.getPassword());

        try {
            User savedAdmin = userService.createFirstAdmin(admin, request.getBootstrapToken());
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "message", "Initial administrator account created",
                    "userId", savedAdmin.getId()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", ex.getMessage()));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "message", "An administrator has already been created or the account details are already in use"));
        }
    }

    @PostMapping("/signup")
    public ResponseEntity<Map<String, Object>> signup(@RequestBody UserRequestDto request) {
        if (request.getUserName() == null || request.getUserName().isBlank()
                || request.getEmail() == null || request.getEmail().isBlank()
                || request.getPassword() == null || request.getPassword().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Username, email, and password are required"));
        }

        String userName = request.getUserName().trim();
        if (userService.existsByUserName(userName)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Username is already taken"));
        }
        if (userService.existsByEmail(request.getEmail())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Email is already registered"));
        }

        User user = new User();
        user.setUserName(userName);
        user.setEmail(request.getEmail().trim());
        user.setPassword(request.getPassword());
        User savedUser;
        try {
            savedUser = userService.saveNewUser(user);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Username or email is already registered"));
        }

        Map<String, Object> response = new HashMap<>();
        response.put("message", "User registered successfully");
        response.put("userId", savedUser.getId());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/password-reset/request")
    public ResponseEntity<Map<String, String>> requestPasswordResetCode(
            @RequestBody(required = false) PasswordResetRequestDto request) {
        try {
            String email = request == null ? null : request.getEmail();
            return ResponseEntity.accepted().body(Map.of(
                    "message", passwordResetService.requestCode(email)));
        } catch (EmailDeliveryUnavailableException exception) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "message", "Password reset email is temporarily unavailable. Please try again later."));
        }
    }

    @PostMapping("/password-reset/complete")
    public ResponseEntity<Map<String, String>> completePasswordReset(
            @RequestBody(required = false) PasswordResetCompleteDto request) {
        String email = request == null ? null : request.getEmail();
        String code = request == null ? null : request.getCode();
        String newPassword = request == null ? null : request.getNewPassword();
        if (newPassword == null || newPassword.length() < 12 || newPassword.length() > 72
                || newPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Choose a password between 12 and 72 characters."));
        }
        if (!passwordResetService.completeReset(email, code, newPassword)) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "The verification code is invalid or expired. Request a new code and try again."));
        }
        return ResponseEntity.ok(Map.of("message", "Password updated. You can sign in with it now."));
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(@RequestBody UserRequestDto user) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(user.getUserName(), user.getPassword()));
            
            UserDetails userDetails = userDetailsService.loadUserByUsername(user.getUserName());
            List<String> roles = userDetails.getAuthorities().stream()
                    .map(auth -> auth.getAuthority().replace("ROLE_", ""))
                    .collect(Collectors.toList());
            String jwt = jwtUtil.generateToken(userDetails.getUsername(), roles);
            return new ResponseEntity<>(jwt, HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>("Incorrect username or password", HttpStatus.BAD_REQUEST);
        }
    }

}
