package com.medhead.api.application.service;

import java.util.Objects;
import java.util.Optional;

import com.medhead.api.application.port.in.SelectHospitalUseCase;
import com.medhead.api.application.port.out.HospitalCatalog;
import com.medhead.api.domain.model.Hospital;
import com.medhead.api.domain.model.Specialty;
import com.medhead.api.domain.service.NearestHospitalSelector;

/** Loads hospital reference data and delegates emergency eligibility selection to the domain. */
public final class SelectHospitalService implements SelectHospitalUseCase {

    private final HospitalCatalog hospitalCatalog;
    private final NearestHospitalSelector selector;

    /** Creates the use case backed by the configured hospital catalog. */
    public SelectHospitalService(HospitalCatalog hospitalCatalog) {
        this.hospitalCatalog = Objects.requireNonNull(hospitalCatalog, "hospitalCatalog must not be null");
        this.selector = new NearestHospitalSelector();
    }

    /** {@inheritDoc} */
    @Override
    public Optional<Hospital> selectNearestEligible(
            Specialty specialty, double requesterLatitude, double requesterLongitude) {
        return selector.selectNearestEligible(
                hospitalCatalog.findAll(), specialty, requesterLatitude, requesterLongitude);
    }
}
