package com.medhead.api.application.port.out;

import java.util.Objects;

import com.medhead.api.domain.model.Reservation;

/** Stored idempotency fingerprint and the reservation created for that request. */
public record EmergencyReservationRecord(String requestFingerprint, Reservation reservation) {

    /** Ensures both persisted values are available for replay checks. */
    public EmergencyReservationRecord {
        Objects.requireNonNull(requestFingerprint, "requestFingerprint must not be null");
        Objects.requireNonNull(reservation, "reservation must not be null");
    }
}
