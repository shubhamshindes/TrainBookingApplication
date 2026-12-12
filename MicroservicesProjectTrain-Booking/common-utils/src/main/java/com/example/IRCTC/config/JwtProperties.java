package com.example.IRCTC.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Runtime configuration shared by all services that issue or verify JWTs. */
@Component
@ConfigurationProperties(prefix = "app.security.jwt")
public class JwtProperties {

    /** Base64-encoded HMAC key. Supply this through APP_SECURITY_JWT_SECRET. */
    private String secret = "";
    private Duration expiration = Duration.ofHours(24);

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public Duration getExpiration() {
        return expiration;
    }

    public void setExpiration(Duration expiration) {
        this.expiration = expiration;
    }
}
