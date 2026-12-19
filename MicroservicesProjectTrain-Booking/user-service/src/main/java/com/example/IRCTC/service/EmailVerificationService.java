package com.example.IRCTC.service;

import com.example.IRCTC.entity.EmailVerificationChallenge;
import com.example.IRCTC.entity.User;
import com.example.IRCTC.repository.EmailVerificationChallengeRepository;
import com.example.IRCTC.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class EmailVerificationService {
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;
    private static final String GENERIC_MESSAGE =
            "If the account has an unverified email address, we will send a verification code.";

    private final UserRepository userRepository;
    private final EmailVerificationChallengeRepository challengeRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationCodeDeliveryService codeDeliveryService;

    public EmailVerificationService(
            UserRepository userRepository,
            EmailVerificationChallengeRepository challengeRepository,
            PasswordEncoder passwordEncoder,
            VerificationCodeDeliveryService codeDeliveryService) {
        this.userRepository = userRepository;
        this.challengeRepository = challengeRepository;
        this.passwordEncoder = passwordEncoder;
        this.codeDeliveryService = codeDeliveryService;
    }

    @Transactional
    public String requestCode(String suppliedUserName) {
        if (!codeDeliveryService.isConfigured(VerificationChannel.EMAIL)) {
            throw new CodeDeliveryUnavailableException("Email verification is not configured");
        }
        String userName = normalizeUserName(suppliedUserName);
        if (userName == null) {
            return GENERIC_MESSAGE;
        }

        User user = userRepository.findByUserNameIgnoreCase(userName).orElse(null);
        if (user == null || user.isEmailVerified() || !StringUtils.hasText(user.getEmail())) {
            return GENERIC_MESSAGE;
        }

        Instant now = Instant.now();
        EmailVerificationChallenge challenge =
                challengeRepository.findByUserNameForUpdate(userName).orElse(null);
        if (challenge != null && challenge.getRequestedAt().plus(RESEND_COOLDOWN).isAfter(now)) {
            return GENERIC_MESSAGE;
        }

        String code = PasswordResetService.newCode();
        if (challenge == null) {
            challenge = new EmailVerificationChallenge();
            challenge.setUserName(userName);
        }
        challenge.setCodeHash(passwordEncoder.encode(code));
        challenge.setRequestedAt(now);
        challenge.setExpiresAt(now.plus(CODE_LIFETIME));
        challenge.setAttempts(0);
        challengeRepository.save(challenge);

        String message = "Your Trackline email verification code is " + code + ". "
                + "It expires in 10 minutes.";
        codeDeliveryService.send(
                VerificationChannel.EMAIL,
                user.getEmail(),
                "Your Trackline email verification code",
                message);
        return GENERIC_MESSAGE;
    }

    @Transactional
    public boolean verifyCode(String suppliedUserName, String code) {
        String userName = normalizeUserName(suppliedUserName);
        if (userName == null || code == null || !code.matches("\\d{6}")) {
            return false;
        }

        EmailVerificationChallenge challenge =
                challengeRepository.findByUserNameForUpdate(userName).orElse(null);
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

        User user = userRepository.findByUserNameIgnoreCase(userName).orElse(null);
        if (user == null || !StringUtils.hasText(user.getEmail())) {
            challengeRepository.delete(challenge);
            return false;
        }
        user.setEmailVerified(true);
        userRepository.save(user);
        challengeRepository.delete(challenge);
        return true;
    }

    private static String normalizeUserName(String userName) {
        if (!StringUtils.hasText(userName)) {
            return null;
        }
        String normalized = userName.trim().toLowerCase(Locale.ROOT);
        return normalized.length() <= 255 ? normalized : null;
    }
}
