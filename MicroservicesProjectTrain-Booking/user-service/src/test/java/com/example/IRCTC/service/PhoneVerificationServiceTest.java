package com.example.IRCTC.service;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.IRCTC.entity.PhoneVerificationChallenge;
import com.example.IRCTC.entity.User;
import com.example.IRCTC.repository.PhoneVerificationChallengeRepository;
import com.example.IRCTC.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class PhoneVerificationServiceTest {
    @Mock
    private UserRepository userRepository;

    @Mock
    private PhoneVerificationChallengeRepository challengeRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private VerificationCodeDeliveryService codeDeliveryService;

    @Test
    void verifiesAndMarksTheStoredPhoneNumberAsTrusted() {
        PhoneVerificationService service = new PhoneVerificationService(
                userRepository, challengeRepository, passwordEncoder, codeDeliveryService);
        User user = new User();
        user.setUserName("passenger");
        user.setPhoneNumber("+14155550123");
        when(codeDeliveryService.isConfigured(VerificationChannel.SMS)).thenReturn(true);
        when(userRepository.findByUserNameIgnoreCase("passenger")).thenReturn(Optional.of(user));
        when(challengeRepository.findByUserNameForUpdate("passenger")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenAnswer(invocation -> invocation.getArgument(0));

        service.requestCode("passenger");

        ArgumentCaptor<PhoneVerificationChallenge> challengeCaptor =
                ArgumentCaptor.forClass(PhoneVerificationChallenge.class);
        verify(challengeRepository).save(challengeCaptor.capture());
        String code = challengeCaptor.getValue().getCodeHash();
        when(challengeRepository.findByUserNameForUpdate("passenger"))
                .thenReturn(Optional.of(challengeCaptor.getValue()));
        when(passwordEncoder.matches(code, code)).thenReturn(true);

        assertTrue(service.verifyCode("passenger", code));
        assertTrue(user.isPhoneVerified());
        verify(challengeRepository).delete(challengeCaptor.getValue());
    }
}
