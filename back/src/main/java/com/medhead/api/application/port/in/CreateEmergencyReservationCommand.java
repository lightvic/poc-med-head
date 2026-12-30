package com.medhead.api.application.port.in;

import java.util.Objects;

import com.medhead.api.domain.model.Specialty;

/** Validated emergency-routing data after the REST adapter has parsed the request. */
public record CreateEmergencyReservationCommand(Specialty specialty, double latitude, double longitude) {

    /** Ensures the command contains a supported specialty and valid WGS 84 coordinates. */
    public CreateEmergencyReservationCommand {
        Objects.requireNonNull(specialty, "specialty must not be null");
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Latitude must be between -90 and 90");
        }
        if (!Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Longitude must be between -180 and 180");
        }
    }
}
