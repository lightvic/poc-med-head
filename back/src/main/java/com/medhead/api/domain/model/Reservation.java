package com.medhead.api.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A confirmed allocation of one available hospital bed. */
public record Reservation(
        UUID id,
        Hospital hospital,
        Specialty specialty,
        Instant reservedAt,
        int availableBedsAfterReservation) {

    /** Validates a persisted emergency reservation. */
    public Reservation {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(hospital, "hospital must not be null");
        Objects.requireNonNull(specialty, "specialty must not be null");
        Objects.requireNonNull(reservedAt, "reservedAt must not be null");
        if (availableBedsAfterReservation < 0) {
            throw new IllegalArgumentException("Available beds after reservation must not be negative");
        }
    }
}
