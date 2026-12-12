package com.example.IRCTC.exceptions;

import java.time.Instant;

/** Stable JSON error contract returned by REST and security handlers. */
public record ErrorResponse(String message, int status, String error, Instant timestamp, String path) {

    public ErrorResponse(String message, int status, String error, String path) {
        this(message, status, error, Instant.now(), path);
    }
}
