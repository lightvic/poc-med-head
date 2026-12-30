package com.medhead.api.domain.model;

import java.util.Objects;
import java.util.Set;

/** Immutable hospital reference data used by the emergency routing domain.
 *
 * @param id stable internal identifier
 * @param name fictional display name
 * @param latitude WGS 84 latitude in decimal degrees
 * @param longitude WGS 84 longitude in decimal degrees
 * @param availableBeds number of currently available beds in the fixture
 * @param specialties supported NHS specialties
 */
public record Hospital(
        String id,
        String name,
        double latitude,
        double longitude,
        int availableBeds,
        Set<Specialty> specialties) {

    /** Validates and freezes a hospital's reference data. */
    public Hospital {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Hospital id must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Hospital name must not be blank");
        }
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Hospital latitude must be between -90 and 90");
        }
        if (!Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Hospital longitude must be between -180 and 180");
        }
        if (availableBeds < 0) {
            throw new IllegalArgumentException("Available beds must not be negative");
        }
        specialties = Set.copyOf(Objects.requireNonNull(specialties, "specialties must not be null"));
        if (specialties.isEmpty()) {
            throw new IllegalArgumentException("A hospital must have at least one specialty");
        }
    }
}
