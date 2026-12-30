package com.medhead.api.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.medhead.api.adapter.out.catalog.ReferenceHospitalCatalog;
import com.medhead.api.domain.model.Specialty;

class SelectHospitalServiceTest {

    @Test
    void selectsFredBrooksForTheReferenceCardiologyRequest() {
        SelectHospitalService service = new SelectHospitalService(new ReferenceHospitalCatalog());

        var selected = service.selectNearestEligible(Specialty.CARDIOLOGY, 51.5, -0.1);

        assertEquals("fred-brooks", selected.orElseThrow().id());
    }
}
