package com.medhead.api.adapter.in.web;

/** Indicates malformed JSON content or an invalid idempotency header. */
public final class BadEmergencyRequestException extends RuntimeException {

    /** Creates a bad-request exception with a safe client-facing detail. */
    public BadEmergencyRequestException(String message) {
        super(message);
    }
}
