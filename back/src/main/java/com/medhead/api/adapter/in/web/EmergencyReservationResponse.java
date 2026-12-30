package com.medhead.api.adapter.in.web;

import java.time.Instant;
import java.util.UUID;

import com.medhead.api.domain.model.Specialty;

/** API response representation of a confirmed emergency bed reservation. */
public record EmergencyReservationResponse(
        UUID reservationId,
        HospitalReference hospital,
        Specialty specialty,
        String status,
        Instant reservedAt,
        int availableBedsAfterReservation) {

    /** Hospital identity returned by the reservation API. */
    public record HospitalReference(String id, String name) {
    }
}
