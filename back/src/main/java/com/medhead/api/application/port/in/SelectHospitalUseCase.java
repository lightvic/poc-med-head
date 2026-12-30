package com.medhead.api.application.port.in;

import java.util.Optional;

import com.medhead.api.domain.model.Hospital;
import com.medhead.api.domain.model.Specialty;

/** Selects the nearest hospital eligible for an emergency request. */
public interface SelectHospitalUseCase {

    /**
     * Selects a hospital with the requested specialty and at least one available bed.
     *
     * @param specialty requested specialty
     * @param requesterLatitude WGS 84 latitude in decimal degrees
     * @param requesterLongitude WGS 84 longitude in decimal degrees
     * @return the nearest eligible hospital, or empty if none can accept the request
     */
    Optional<Hospital> selectNearestEligible(
            Specialty specialty, double requesterLatitude, double requesterLongitude);
}
