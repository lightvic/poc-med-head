package com.medhead.api.domain.service;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.medhead.api.domain.model.Hospital;
import com.medhead.api.domain.model.Specialty;

/** Selects the closest hospital that can accept a request for a specialty. */
public final class NearestHospitalSelector {

    private static final double EARTH_MEAN_RADIUS_KILOMETRES = 6_371.0088;

    /** Creates a stateless selector. */
    public NearestHospitalSelector() {
    }

    /**
     * Finds the eligible hospital with the shortest great-circle distance from a request location.
     * A hospital is eligible when it offers the requested specialty and has at least one free bed.
     *
     * @param hospitals reference hospitals to consider
     * @param specialty requested specialty
     * @param requesterLatitude WGS 84 latitude in decimal degrees
     * @param requesterLongitude WGS 84 longitude in decimal degrees
     * @return the nearest eligible hospital, or empty when no hospital is eligible
     * @throws NullPointerException if hospitals or specialty is null
     * @throws IllegalArgumentException if the request coordinates are not finite WGS 84 coordinates
     */
    public Optional<Hospital> selectNearestEligible(
            List<Hospital> hospitals,
            Specialty specialty,
            double requesterLatitude,
            double requesterLongitude) {
        Objects.requireNonNull(hospitals, "hospitals must not be null");
        Objects.requireNonNull(specialty, "specialty must not be null");
        validateCoordinates(requesterLatitude, requesterLongitude);

        return hospitals.stream()
                .filter(hospital -> hospital.availableBeds() > 0)
                .filter(hospital -> hospital.specialties().contains(specialty))
                .min(Comparator.comparingDouble(hospital -> distanceKilometres(
                        requesterLatitude, requesterLongitude, hospital.latitude(), hospital.longitude())));
    }

    private static void validateCoordinates(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Requester latitude must be between -90 and 90");
        }
        if (!Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Requester longitude must be between -180 and 180");
        }
    }

    private static double distanceKilometres(
            double latitudeA, double longitudeA, double latitudeB, double longitudeB) {
        double latitudeDelta = Math.toRadians(latitudeB - latitudeA);
        double longitudeDelta = Math.toRadians(longitudeB - longitudeA);
        double latitudeARadians = Math.toRadians(latitudeA);
        double latitudeBRadians = Math.toRadians(latitudeB);
        double haversine = Math.pow(Math.sin(latitudeDelta / 2), 2)
                + Math.cos(latitudeARadians) * Math.cos(latitudeBRadians)
                * Math.pow(Math.sin(longitudeDelta / 2), 2);
        double centralAngle = 2 * Math.atan2(Math.sqrt(haversine), Math.sqrt(1 - Math.min(1, haversine)));
        return EARTH_MEAN_RADIUS_KILOMETRES * centralAngle;
    }
}
