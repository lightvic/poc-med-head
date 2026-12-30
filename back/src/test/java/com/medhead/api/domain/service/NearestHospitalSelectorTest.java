package com.medhead.api.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.medhead.api.domain.model.Hospital;
import com.medhead.api.domain.model.Specialty;

class NearestHospitalSelectorTest {

    private final NearestHospitalSelector selector = new NearestHospitalSelector();

    @Test
    void selectsTheNearestEligibleHospitalRegardlessOfCatalogOrder() {
        Hospital farther = hospital("farther", 51.7, -0.1, 4, Specialty.CARDIOLOGY);
        Hospital nearer = hospital("nearer", 51.51, -0.1, 1, Specialty.CARDIOLOGY);

        var selected = selector.selectNearestEligible(
                List.of(farther, nearer), Specialty.CARDIOLOGY, 51.5, -0.1);

        assertEquals("nearer", selected.orElseThrow().id());
    }

    @Test
    void excludesHospitalsWithoutTheSpecialtyOrAnAvailableBed() {
        Hospital wrongSpecialty = hospital("wrong-specialty", 51.5001, -0.1, 4,
                Specialty.CLINICAL_IMMUNOLOGY);
        Hospital full = hospital("full", 51.5002, -0.1, 0, Specialty.CARDIOLOGY);
        Hospital eligible = hospital("eligible", 51.8, -0.1, 1, Specialty.CARDIOLOGY);

        var selected = selector.selectNearestEligible(
                List.of(wrongSpecialty, full, eligible), Specialty.CARDIOLOGY, 51.5, -0.1);

        assertEquals("eligible", selected.orElseThrow().id());
    }

    @Test
    void returnsEmptyWhenNoHospitalIsEligible() {
        var selected = selector.selectNearestEligible(
                List.of(hospital("full", 51.5, -0.1, 0, Specialty.CARDIOLOGY)),
                Specialty.CARDIOLOGY,
                51.5,
                -0.1);

        assertFalse(selected.isPresent());
    }

    @Test
    void rejectsCoordinatesOutsideTheGeographicRanges() {
        List<Hospital> hospitals = List.of(hospital("eligible", 51.5, -0.1, 1, Specialty.CARDIOLOGY));

        assertThrows(IllegalArgumentException.class,
                () -> selector.selectNearestEligible(hospitals, Specialty.CARDIOLOGY, 90.1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> selector.selectNearestEligible(hospitals, Specialty.CARDIOLOGY, 0, -180.1));
    }

    @Test
    void rejectsNonFiniteCoordinates() {
        List<Hospital> hospitals = List.of(hospital("eligible", 51.5, -0.1, 1, Specialty.CARDIOLOGY));

        assertThrows(IllegalArgumentException.class,
                () -> selector.selectNearestEligible(hospitals, Specialty.CARDIOLOGY, Double.NaN, 0));
        assertThrows(IllegalArgumentException.class,
                () -> selector.selectNearestEligible(hospitals, Specialty.CARDIOLOGY, 0, Double.POSITIVE_INFINITY));
    }

    private static Hospital hospital(
            String id, double latitude, double longitude, int availableBeds, Specialty specialty) {
        return new Hospital(id, id, latitude, longitude, availableBeds, Set.of(specialty));
    }
}
