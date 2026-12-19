package com.example.IRCTC.service;

import com.example.IRCTC.entity.LoginVerificationChallenge;
import com.example.IRCTC.entity.User;
import com.example.IRCTC.repository.LoginVerificationChallengeRepository;
import com.example.IRCTC.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class LoginVerificationService {
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final LoginVerificationChallengeRepository challengeRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationCodeDeliveryService codeDeliveryService;

    public LoginVerificationService(
            UserRepository userRepository,
            LoginVerificationChallengeRepository challengeRepository,
            PasswordEncoder passwordEncoder,
            VerificationCodeDeliveryService codeDeliveryService) {
        this.userRepository = userRepository;
        this.challengeRepository = challengeRepository;
        this.passwordEncoder = passwordEncoder;
        this.codeDeliveryService = codeDeliveryService;
    }

    @Transactional
    public VerificationChannel requestCode(String suppliedUserName, VerificationChannel requestedChannel) {
        String userName = normalizeUserName(suppliedUserName);
        if (userName == null) {
            throw new CodeDeliveryUnavailableException("Sign-in verification is unavailable");
        }

        Instant now = Instant.now();
        LoginVerificationChallenge challenge = challengeRepository.findByUserNameForUpdate(userName).orElse(null);
        if (challenge != null && challenge.getRequestedAt().plus(RESEND_COOLDOWN).isAfter(now)) {
            return challenge.getChannel();
        }

        User user = userRepository.findByUserNameIgnoreCase(userName).orElse(null);
        if (user == null) {
            throw new CodeDeliveryUnavailableException("Sign-in verification is unavailable");
        }
        if (requestedChannel == VerificationChannel.EMAIL && !user.isEmailVerified()) {
            throw new CodeDeliveryUnavailableException("The account email address has not been verified");
        }
        if (requestedChannel == VerificationChannel.SMS && !user.isPhoneVerified()) {
            throw new CodeDeliveryUnavailableException("The account mobile number has not been verified");
        }
        String destination = requestedChannel == VerificationChannel.EMAIL ? user.getEmail() : user.getPhoneNumber();
        if (!StringUtils.hasText(destination) || !codeDeliveryService.isConfigured(requestedChannel)) {
            throw new CodeDeliveryUnavailableException("Selected sign-in verification method is unavailable");
        }

        String code = PasswordResetService.newCode();
        if (challenge == null) {
            challenge = new LoginVerificationChallenge();
            challenge.setUserName(userName);
        }
        challenge.setChannel(requestedChannel);
        challenge.setCodeHash(passwordEncoder.encode(code));
        challenge.setRequestedAt(now);
        challenge.setExpiresAt(now.plus(CODE_LIFETIME));
        challenge.setAttempts(0);
        challengeRepository.save(challenge);

        String message = "Your Trackline sign-in code is " + code + ". It expires in 10 minutes. "
                + "If you did not try to sign in, you can ignore this message.";
        codeDeliveryService.send(requestedChannel, destination, "Your Trackline sign-in code", message);
        return requestedChannel;
    }

    @Transactional
    public User verifyCode(String suppliedUserName, String code) {
        String userName = normalizeUserName(suppliedUserName);
        if (userName == null || code == null || !code.matches("\\d{6}")) {
            return null;
        }

        LoginVerificationChallenge challenge = challengeRepository.findByUserNameForUpdate(userName).orElse(null);
        if (challenge == null) {
            return null;
        }
        Instant now = Instant.now();
        if (!challenge.getExpiresAt().isAfter(now) || challenge.getAttempts() >= MAX_ATTEMPTS) {
            challengeRepository.delete(challenge);
            return null;
        }
        if (!passwordEncoder.matches(code, challenge.getCodeHash())) {
            challenge.setAttempts(challenge.getAttempts() + 1);
            if (challenge.getAttempts() >= MAX_ATTEMPTS) {
                challengeRepository.delete(challenge);
            } else {
                challengeRepository.save(challenge);
            }
            return null;
        }

        User user = userRepository.findByUserNameIgnoreCase(userName).orElse(null);
        challengeRepository.delete(challenge);
        return user;
    }

    private static String normalizeUserName(String userName) {
        if (!StringUtils.hasText(userName)) {
            return null;
        }
        String normalized = userName.trim().toLowerCase(Locale.ROOT);
        return normalized.length() <= 255 ? normalized : null;
    }
}
