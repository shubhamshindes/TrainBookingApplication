package com.example.IRCTC.service;

public class CodeDeliveryUnavailableException extends RuntimeException {
    public CodeDeliveryUnavailableException(String message) {
        super(message);
    }

    public CodeDeliveryUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
