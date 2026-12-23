package com.example.IRCTC.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.IRCTC.entity.User;
import com.example.IRCTC.repository.LoginVerificationChallengeRepository;
import com.example.IRCTC.repository.PasswordResetChallengeRepository;
import com.example.IRCTC.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {
    private static final String EMAIL = "passenger@example.com";
    private static final String PHONE = "+14155550123";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetChallengeRepository challengeRepository;

    @Mock
    private LoginVerificationChallengeRepository loginChallengeRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private VerificationCodeDeliveryService codeDeliveryService;

    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(
                userRepository,
                challengeRepository,
                loginChallengeRepository,
                passwordEncoder,
                codeDeliveryService);
    }

    @Test
    void sendsByEmailWithoutSmsWhenEmailDeliverySucceeds() {
        stubChallengeCreation();
        when(codeDeliveryService.isConfigured(VerificationChannel.EMAIL)).thenReturn(true);
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user(true)));

        service.requestCode(EMAIL);

        verify(codeDeliveryService).send(
                eq(VerificationChannel.EMAIL), eq(EMAIL), anyString(), anyString());
        verify(codeDeliveryService, never())
                .send(eq(VerificationChannel.SMS), anyString(), anyString(), anyString());
    }

    @Test
    void sendsBySmsWhenSelectedAndPhoneIsVerified() {
        stubChallengeCreation();
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user(true)));
        when(codeDeliveryService.isConfigured(VerificationChannel.SMS)).thenReturn(true);

        service.requestCode(EMAIL, VerificationChannel.SMS);

        verify(codeDeliveryService).send(
                eq(VerificationChannel.SMS), eq(PHONE), anyString(), anyString());
        verify(codeDeliveryService, never())
                .send(eq(VerificationChannel.EMAIL), anyString(), anyString(), anyString());
    }

    @Test
    void doesNotFallBackToSmsWhenEmailWasSelected() {
        stubChallengeCreation();
        when(codeDeliveryService.isConfigured(VerificationChannel.EMAIL)).thenReturn(true);
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user(true)));
        doThrow(new CodeDeliveryUnavailableException("email down"))
                .when(codeDeliveryService)
                .send(eq(VerificationChannel.EMAIL), eq(EMAIL), anyString(), anyString());

        assertThrows(CodeDeliveryUnavailableException.class, () -> service.requestCode(EMAIL, VerificationChannel.EMAIL));
        verify(codeDeliveryService, never())
                .send(eq(VerificationChannel.SMS), anyString(), anyString(), anyString());
    }

    @Test
    void doesNotSendSmsToAnUnverifiedPhone() {
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user(false)));
        when(codeDeliveryService.isConfigured(VerificationChannel.SMS)).thenReturn(true);

        service.requestCode(EMAIL, VerificationChannel.SMS);
        verify(codeDeliveryService, never())
                .send(eq(VerificationChannel.SMS), anyString(), anyString(), anyString());
        verify(codeDeliveryService, never())
                .send(eq(VerificationChannel.EMAIL), anyString(), anyString(), anyString());
    }

    private static User user(boolean phoneVerified) {
        User user = new User();
        user.setUserName("passenger");
        user.setEmail(EMAIL);
        user.setPhoneNumber(PHONE);
        user.setPhoneVerified(phoneVerified);
        return user;
    }

    private void stubChallengeCreation() {
        when(challengeRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-code");
    }
}
