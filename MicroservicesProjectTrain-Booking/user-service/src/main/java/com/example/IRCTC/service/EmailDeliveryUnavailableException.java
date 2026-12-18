package com.example.IRCTC.service;

public class EmailDeliveryUnavailableException extends RuntimeException {
    public EmailDeliveryUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public EmailDeliveryUnavailableException(String message) {
        super(message);
    }
}
