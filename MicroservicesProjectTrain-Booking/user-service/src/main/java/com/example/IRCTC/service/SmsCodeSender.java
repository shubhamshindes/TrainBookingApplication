package com.example.IRCTC.service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** Sends transactional SMS through the Twilio Messages API without logging destinations or codes. */
@Service
public class SmsCodeSender {
    private final String provider;
    private final String accountSid;
    private final String authToken;
    private final String fromNumber;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public SmsCodeSender(
            @Value("${app.sms.provider:disabled}") String provider,
            @Value("${app.sms.twilio.account-sid:}") String accountSid,
            @Value("${app.sms.twilio.auth-token:}") String authToken,
            @Value("${app.sms.twilio.from-number:}") String fromNumber) {
        this.provider = provider == null ? "disabled" : provider.trim().toLowerCase();
        this.accountSid = accountSid;
        this.authToken = authToken;
        this.fromNumber = fromNumber;
    }

    public boolean isConfigured() {
        return "twilio".equals(provider)
                && StringUtils.hasText(accountSid)
                && StringUtils.hasText(authToken)
                && StringUtils.hasText(fromNumber);
    }

    public void send(String destination, String message) {
        if (!isConfigured()) {
            throw new CodeDeliveryUnavailableException("SMS delivery is not configured");
        }

        String credentials = Base64.getEncoder().encodeToString(
                (accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));
        String form = "To=" + encode(destination)
                + "&From=" + encode(fromNumber)
                + "&Body=" + encode(message);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + accountSid + "/Messages.json"))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Basic " + credentials)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        try {
            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new CodeDeliveryUnavailableException("SMS provider rejected the message");
            }
        } catch (IOException exception) {
            throw new CodeDeliveryUnavailableException("SMS delivery failed", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new CodeDeliveryUnavailableException("SMS delivery was interrupted", exception);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
