package com.example.IRCTC.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class VerificationCodeDeliveryServiceTest {
    @Mock
    private JavaMailSender mailSender;

    @Mock
    private SmsCodeSender smsCodeSender;

    @Test
    void sendsEmailVerificationCodeThroughConfiguredSmtp() {
        VerificationCodeDeliveryService service =
                new VerificationCodeDeliveryService(mailSender, smsCodeSender, "localhost", "noreply@example.com");

        assertTrue(service.isConfigured(VerificationChannel.EMAIL));
        service.send(
                VerificationChannel.EMAIL,
                "passenger@example.com",
                "Your sign-in code",
                "Your code is 123456.");

        ArgumentCaptor<SimpleMailMessage> messageCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        SimpleMailMessage message = messageCaptor.getValue();
        assertEquals("noreply@example.com", message.getFrom());
        assertEquals("passenger@example.com", message.getTo()[0]);
        assertEquals("Your sign-in code", message.getSubject());
        assertEquals("Your code is 123456.", message.getText());
    }
}
