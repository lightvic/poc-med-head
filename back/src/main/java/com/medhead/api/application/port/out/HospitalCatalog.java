package com.medhead.api.application.port.out;

import java.util.List;

import com.medhead.api.domain.model.Hospital;

/** Provides the hospital reference data available to routing use cases. */
public interface HospitalCatalog {

    /** Returns the hospitals currently loaded by the configured catalog adapter. */
    List<Hospital> findAll();
}
