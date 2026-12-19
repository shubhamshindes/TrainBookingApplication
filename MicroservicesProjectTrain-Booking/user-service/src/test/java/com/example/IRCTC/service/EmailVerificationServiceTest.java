package com.example.IRCTC.service;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.IRCTC.entity.EmailVerificationChallenge;
import com.example.IRCTC.entity.User;
import com.example.IRCTC.repository.EmailVerificationChallengeRepository;
import com.example.IRCTC.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {
    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailVerificationChallengeRepository challengeRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private VerificationCodeDeliveryService codeDeliveryService;

    @Test
    void sendsEmailCodeAndMarksEmailVerifiedAfterCodeIsConfirmed() {
        EmailVerificationService service = new EmailVerificationService(
                userRepository, challengeRepository, passwordEncoder, codeDeliveryService);
        User user = new User();
        user.setUserName("passenger");
        user.setEmail("passenger@example.com");
        user.setEmailVerified(false);
        when(codeDeliveryService.isConfigured(VerificationChannel.EMAIL)).thenReturn(true);
        when(userRepository.findByUserNameIgnoreCase("passenger")).thenReturn(Optional.of(user));
        when(challengeRepository.findByUserNameForUpdate("passenger")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenAnswer(invocation -> invocation.getArgument(0));

        service.requestCode("passenger");

        ArgumentCaptor<EmailVerificationChallenge> challengeCaptor =
                ArgumentCaptor.forClass(EmailVerificationChallenge.class);
        verify(challengeRepository).save(challengeCaptor.capture());
        EmailVerificationChallenge challenge = challengeCaptor.getValue();
        String code = challenge.getCodeHash();
        verify(codeDeliveryService).send(
                eq(VerificationChannel.EMAIL),
                eq(user.getEmail()),
                eq("Your Trackline email verification code"),
                anyString());

        when(challengeRepository.findByUserNameForUpdate("passenger")).thenReturn(Optional.of(challenge));
        when(passwordEncoder.matches(code, code)).thenReturn(true);

        assertTrue(service.verifyCode("passenger", code));
        assertTrue(user.isEmailVerified());
        verify(challengeRepository).delete(challenge);
    }
}
