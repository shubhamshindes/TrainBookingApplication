package com.example.IRCTC.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class VerificationCodeDeliveryService {
    private static final Logger logger = LoggerFactory.getLogger(VerificationCodeDeliveryService.class);

    private final JavaMailSender mailSender;
    private final SmsCodeSender smsCodeSender;
    private final String mailHost;
    private final String mailFrom;

    public VerificationCodeDeliveryService(
            JavaMailSender mailSender,
            SmsCodeSender smsCodeSender,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${app.mail.from:}") String mailFrom) {
        this.mailSender = mailSender;
        this.smsCodeSender = smsCodeSender;
        this.mailHost = mailHost;
        this.mailFrom = mailFrom;
    }

    public boolean isConfigured(VerificationChannel channel) {
        return channel == VerificationChannel.EMAIL
                ? StringUtils.hasText(mailHost) && StringUtils.hasText(mailFrom)
                : smsCodeSender.isConfigured();
    }

    public void send(VerificationChannel channel, String destination, String subject, String body) {
        if (!isConfigured(channel)) {
            throw new CodeDeliveryUnavailableException("Verification code delivery is not configured");
        }
        if (channel == VerificationChannel.EMAIL) {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(destination);
            message.setSubject(subject);
            message.setText(body);
            try {
                mailSender.send(message);
            } catch (MailException exception) {
                Throwable rootCause = exception;
                while (rootCause.getCause() != null && rootCause.getCause() != rootCause) {
                    rootCause = rootCause.getCause();
                }
                logger.warn("Verification email delivery failed ({}; root cause {})",
                        exception.getClass().getSimpleName(), rootCause.getClass().getSimpleName());
                throw new CodeDeliveryUnavailableException("Verification email delivery failed", exception);
            }
        } else {
            smsCodeSender.send(destination, body);
        }
    }
}
