package com.example.IRCTC.service;

import com.example.IRCTC.entity.PasswordResetChallenge;
import com.example.IRCTC.entity.User;
import com.example.IRCTC.repository.LoginVerificationChallengeRepository;
import com.example.IRCTC.repository.PasswordResetChallengeRepository;
import com.example.IRCTC.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class PasswordResetService {
    private static final Logger logger = LoggerFactory.getLogger(PasswordResetService.class);
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String GENERIC_REQUEST_MESSAGE =
            "If an account matches that email, we will send a verification code.";

    private final UserRepository userRepository;
    private final PasswordResetChallengeRepository challengeRepository;
    private final LoginVerificationChallengeRepository loginChallengeRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationCodeDeliveryService codeDeliveryService;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetChallengeRepository challengeRepository,
            LoginVerificationChallengeRepository loginChallengeRepository,
            PasswordEncoder passwordEncoder,
            VerificationCodeDeliveryService codeDeliveryService) {
        this.userRepository = userRepository;
        this.challengeRepository = challengeRepository;
        this.loginChallengeRepository = loginChallengeRepository;
        this.passwordEncoder = passwordEncoder;
        this.codeDeliveryService = codeDeliveryService;
    }

    @Transactional
    public String requestCode(String suppliedEmail) {
        if (!codeDeliveryService.isConfigured(VerificationChannel.EMAIL)
                && !codeDeliveryService.isConfigured(VerificationChannel.SMS)) {
            throw new CodeDeliveryUnavailableException("Password recovery delivery is not configured");
        }
        String email = normalizeEmail(suppliedEmail);
        if (email == null) {
            return GENERIC_REQUEST_MESSAGE;
        }

        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            return GENERIC_REQUEST_MESSAGE;
        }

        Instant now = Instant.now();
        PasswordResetChallenge challenge = challengeRepository.findByEmailForUpdate(email).orElse(null);
        if (challenge != null && challenge.getRequestedAt().plus(RESEND_COOLDOWN).isAfter(now)) {
            return GENERIC_REQUEST_MESSAGE;
        }

        String code = newCode();
        if (challenge == null) {
            challenge = new PasswordResetChallenge();
            challenge.setEmail(email);
        }
        challenge.setCodeHash(passwordEncoder.encode(code));
        challenge.setRequestedAt(now);
        challenge.setExpiresAt(now.plus(CODE_LIFETIME));
        challenge.setAttempts(0);
        challengeRepository.save(challenge);

        String body = "Your Trackline password reset code is " + code + ". It expires in 10 minutes. "
                + "If you did not request this code, you can ignore this message.";
        try {
            codeDeliveryService.send(
                    VerificationChannel.EMAIL,
                    user.getEmail(),
                    "Your Trackline password reset code",
                    body);
        } catch (CodeDeliveryUnavailableException emailFailure) {
            if (!user.isPhoneVerified() || !StringUtils.hasText(user.getPhoneNumber())) {
                logger.warn("Password reset email unavailable and no verified SMS fallback is available");
                throw emailFailure;
            }
            logger.warn("Password reset email unavailable; attempting verified SMS fallback");
            codeDeliveryService.send(
                    VerificationChannel.SMS,
                    user.getPhoneNumber(),
                    "Your Trackline password reset code",
                    body);
        }
        return GENERIC_REQUEST_MESSAGE;
    }

    @Transactional
    public boolean completeReset(String suppliedEmail, String code, String newPassword) {
        String email = normalizeEmail(suppliedEmail);
        if (email == null || code == null || !code.matches("\\d{6}") || !isValidPassword(newPassword)) {
            return false;
        }

        PasswordResetChallenge challenge = challengeRepository.findByEmailForUpdate(email).orElse(null);
        if (challenge == null) {
            return false;
        }
        Instant now = Instant.now();
        if (!challenge.getExpiresAt().isAfter(now) || challenge.getAttempts() >= MAX_ATTEMPTS) {
            challengeRepository.delete(challenge);
            return false;
        }
        if (!passwordEncoder.matches(code, challenge.getCodeHash())) {
            challenge.setAttempts(challenge.getAttempts() + 1);
            if (challenge.getAttempts() >= MAX_ATTEMPTS) {
                challengeRepository.delete(challenge);
            } else {
                challengeRepository.save(challenge);
            }
            return false;
        }

        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            challengeRepository.delete(challenge);
            return false;
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        loginChallengeRepository.deleteByUserName(user.getUserName());
        challengeRepository.delete(challenge);
        return true;
    }

    static String newCode() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    private static String normalizeEmail(String email) {
        if (!StringUtils.hasText(email)) {
            return null;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return normalized.length() <= 254 && normalized.contains("@") ? normalized : null;
    }

    private static boolean isValidPassword(String password) {
        if (password == null || password.length() < 12 || password.length() > 72) {
            return false;
        }
        return password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72;
    }
}
