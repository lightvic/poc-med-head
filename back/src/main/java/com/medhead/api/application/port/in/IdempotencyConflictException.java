package com.medhead.api.application.port.in;

/** Indicates that an idempotency key was reused for a different request body. */
public final class IdempotencyConflictException extends RuntimeException {

    /** Creates the idempotency conflict outcome. */
    public IdempotencyConflictException() {
        super("Idempotency key is associated with a different request");
    }
}
