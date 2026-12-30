package com.medhead.api.adapter.out.catalog;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.medhead.api.application.port.out.HospitalCatalog;
import com.medhead.api.domain.model.Hospital;
import com.medhead.api.domain.model.Specialty;

/** In-memory fixture of the fictional hospitals used by the MedHead PoC. */
@Component
public class ReferenceHospitalCatalog implements HospitalCatalog {

    private static final List<Hospital> HOSPITALS = List.of(
            new Hospital("fred-brooks", "Fred Brooks", 51.5, -0.1, 2,
                    Set.of(Specialty.CARDIOLOGY, Specialty.CLINICAL_IMMUNOLOGY)),
            new Hospital("julia-crusher", "Julia Crusher", 51.6, -0.1, 0,
                    Set.of(Specialty.CARDIOLOGY)),
            new Hospital("beverly-bashir", "Beverly Bashir", 51.7, -0.1, 5,
                    Set.of(Specialty.CLINICAL_IMMUNOLOGY, Specialty.DIAGNOSTIC_NEUROPATHOLOGY)));

    /** Creates the fixture catalog used in local development and the PoC. */
    public ReferenceHospitalCatalog() {
    }

    /** Returns the immutable set of fictional hospitals in the reference fixture. */
    @Override
    public List<Hospital> findAll() {
        return HOSPITALS;
    }
}
