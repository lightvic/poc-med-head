package com.medhead.api.adapter.out.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.medhead.api.domain.model.Hospital;
import com.medhead.api.domain.model.Specialty;

class ReferenceHospitalCatalogTest {

    private final ReferenceHospitalCatalog catalog = new ReferenceHospitalCatalog();

    @Test
    void containsTheThreeFictionalHospitalsAndTheirReferenceData() {
        Map<String, Hospital> hospitals = catalog.findAll().stream()
                .collect(Collectors.toMap(Hospital::name, hospital -> hospital));

        assertEquals(Set.of("Fred Brooks", "Julia Crusher", "Beverly Bashir"), hospitals.keySet());
        assertHospital(hospitals.get("Fred Brooks"), "fred-brooks", 2,
                Set.of(Specialty.CARDIOLOGY, Specialty.CLINICAL_IMMUNOLOGY));
        assertHospital(hospitals.get("Julia Crusher"), "julia-crusher", 0,
                Set.of(Specialty.CARDIOLOGY));
        assertHospital(hospitals.get("Beverly Bashir"), "beverly-bashir", 5,
                Set.of(Specialty.CLINICAL_IMMUNOLOGY, Specialty.DIAGNOSTIC_NEUROPATHOLOGY));

        assertEquals("Cardiology", Specialty.CARDIOLOGY.displayName());
        assertEquals("320", Specialty.CARDIOLOGY.referenceCode());
        assertEquals("NHS Main Specialty", Specialty.CARDIOLOGY.referenceSet());
        assertEquals("Clinical Immunology", Specialty.CLINICAL_IMMUNOLOGY.displayName());
        assertEquals("313", Specialty.CLINICAL_IMMUNOLOGY.referenceCode());
        assertEquals("NHS Main Specialty", Specialty.CLINICAL_IMMUNOLOGY.referenceSet());
        assertEquals("Diagnostic Neuropathology", Specialty.DIAGNOSTIC_NEUROPATHOLOGY.displayName());
        assertEquals("086", Specialty.DIAGNOSTIC_NEUROPATHOLOGY.referenceCode());
        assertEquals("NHS Occupation", Specialty.DIAGNOSTIC_NEUROPATHOLOGY.referenceSet());
    }

    private static void assertHospital(
            Hospital hospital, String id, int availableBeds, Set<Specialty> specialties) {
        assertEquals(id, hospital.id());
        assertEquals(availableBeds, hospital.availableBeds());
        assertEquals(specialties, hospital.specialties());
    }
}
