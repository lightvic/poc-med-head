package com.medhead.api.application.port.in;

import java.util.Objects;

import com.medhead.api.domain.model.Reservation;

/** Reservation returned by the use case and whether it was replayed for an idempotent request. */
public record EmergencyReservationResult(Reservation reservation, boolean replayed) {

    /** Ensures a result always carries its confirmed reservation. */
    public EmergencyReservationResult {
        Objects.requireNonNull(reservation, "reservation must not be null");
    }
}
