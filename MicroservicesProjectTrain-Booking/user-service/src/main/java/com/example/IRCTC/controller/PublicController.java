package com.example.IRCTC.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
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
import com.example.IRCTC.dto.LoginVerificationRequestDto;
import com.example.IRCTC.dto.PhoneVerificationRequestDto;
import com.example.IRCTC.dto.PhoneVerificationCompleteDto;
import com.example.IRCTC.dto.EmailVerificationRequestDto;
import com.example.IRCTC.dto.EmailVerificationCompleteDto;
import com.example.IRCTC.service.PasswordResetService;
import com.example.IRCTC.service.LoginVerificationService;
import com.example.IRCTC.service.PhoneVerificationService;
import com.example.IRCTC.service.EmailVerificationService;
import com.example.IRCTC.service.VerificationChannel;
import com.example.IRCTC.service.CodeDeliveryUnavailableException;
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
    private PhoneVerificationService phoneVerificationService;

    @Autowired
    private EmailVerificationService emailVerificationService;

    @Autowired
    private LoginVerificationService loginVerificationService;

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
        if (request == null || request.getUserName() == null || request.getUserName().isBlank()
                || request.getEmail() == null || request.getEmail().isBlank()
                || request.getPassword() == null || request.getPassword().isBlank()
                || request.getPhoneNumber() == null
                || !request.getPhoneNumber().trim().matches("\\+[1-9]\\d{7,14}")) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Username, email, password, and an international-format mobile number are required"));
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
        user.setEmailVerified(false);
        user.setPhoneNumber(request.getPhoneNumber().trim());
        user.setPassword(request.getPassword());
        User savedUser;
        try {
            savedUser = userService.saveNewUser(user);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Username, email, or mobile number is already registered"));
        }

        Map<String, Object> response = new HashMap<>();
        response.put("message", "User registered. Verify your email address or mobile number to continue.");
        response.put("userId", savedUser.getId());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/email-verification/request")
    public ResponseEntity<Map<String, String>> requestEmailVerification(
            @RequestBody(required = false) EmailVerificationRequestDto request) {
        try {
            String userName = request == null ? null : request.getUserName();
            return ResponseEntity.accepted().body(Map.of(
                    "message", emailVerificationService.requestCode(userName)));
        } catch (CodeDeliveryUnavailableException exception) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "message", "Email verification is temporarily unavailable. Please try again later."));
        }
    }

    @PostMapping("/email-verification/verify")
    public ResponseEntity<Map<String, String>> verifyEmail(
            @RequestBody(required = false) EmailVerificationCompleteDto request) {
        String userName = request == null ? null : request.getUserName();
        String code = request == null ? null : request.getCode();
        if (!emailVerificationService.verifyCode(userName, code)) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "The verification code is invalid or expired. Request a new code and try again."));
        }
        return ResponseEntity.ok(Map.of("message", "Email address verified."));
    }

    @PostMapping("/phone-verification/request")
    public ResponseEntity<Map<String, String>> requestPhoneVerification(
            @RequestBody(required = false) PhoneVerificationRequestDto request) {
        try {
            String userName = request == null ? null : request.getUserName();
            return ResponseEntity.accepted().body(Map.of(
                    "message", phoneVerificationService.requestCode(userName)));
        } catch (CodeDeliveryUnavailableException exception) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "message", "SMS verification is temporarily unavailable. Please try again later."));
        }
    }

    @PostMapping("/phone-verification/verify")
    public ResponseEntity<Map<String, String>> verifyPhone(
            @RequestBody(required = false) PhoneVerificationCompleteDto request) {
        String userName = request == null ? null : request.getUserName();
        String code = request == null ? null : request.getCode();
        if (!phoneVerificationService.verifyCode(userName, code)) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "The verification code is invalid or expired. Request a new code and try again."));
        }
        return ResponseEntity.ok(Map.of("message", "Mobile number verified."));
    }

    @PostMapping("/password-reset/request")
    public ResponseEntity<Map<String, String>> requestPasswordResetCode(
            @RequestBody(required = false) PasswordResetRequestDto request) {
        VerificationChannel channel;
        try {
            channel = parseVerificationChannel(request == null ? null : request.getChannel());
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", "Choose email or SMS verification."));
        }
        try {
            String email = request == null ? null : request.getEmail();
            return ResponseEntity.accepted().body(Map.of(
                    "message", passwordResetService.requestCode(email, channel)));
        } catch (CodeDeliveryUnavailableException exception) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "message", "Password reset delivery is temporarily unavailable. Please try again later."));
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
    public ResponseEntity<?> login(@RequestBody(required = false) UserRequestDto user) {
        if (user == null || user.getUserName() == null || user.getPassword() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Username and password are required."));
        }
        VerificationChannel channel;
        try {
            channel = parseVerificationChannel(user.getChannel());
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", "Choose email or SMS verification."));
        }
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(user.getUserName(), user.getPassword()));
        } catch (AuthenticationException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Incorrect username or password."));
        }

        try {
            VerificationChannel deliveryChannel = loginVerificationService.requestCode(user.getUserName(), channel);
            return ResponseEntity.accepted().body(Map.of(
                    "requiresVerification", true,
                    "channel", deliveryChannel.name(),
                    "message", "Enter the verification code sent to your account."));
        } catch (CodeDeliveryUnavailableException exception) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "message", "Sign-in verification is temporarily unavailable. Please try again later."));
        }
    }

    @PostMapping("/login/verify")
    public ResponseEntity<?> verifyLogin(@RequestBody(required = false) LoginVerificationRequestDto request) {
        if (request == null || request.getUserName() == null || request.getCode() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Username and verification code are required."));
        }
        User verifiedUser = loginVerificationService.verifyCode(request.getUserName(), request.getCode());
        if (verifiedUser == null) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "The verification code is invalid or expired. Sign in again to request another code."));
        }
        UserDetails userDetails = userDetailsService.loadUserByUsername(verifiedUser.getUserName());
        List<String> roles = userDetails.getAuthorities().stream()
                .map(auth -> auth.getAuthority().replace("ROLE_", ""))
                .collect(Collectors.toList());
        return ResponseEntity.ok(jwtUtil.generateToken(userDetails.getUsername(), roles));
    }

    private static VerificationChannel parseVerificationChannel(String suppliedChannel) {
        if (suppliedChannel == null || suppliedChannel.isBlank()) {
            return VerificationChannel.EMAIL;
        }
        try {
            return VerificationChannel.valueOf(suppliedChannel.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unsupported verification channel", exception);
        }
    }

}
