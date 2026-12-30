package com.medhead.api.adapter.out.postgres;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.medhead.api.application.port.out.HospitalCatalog;
import com.medhead.api.domain.model.Hospital;
import com.medhead.api.domain.model.Specialty;

/** Seeds the fictitious reference hospitals without resetting existing bed inventory. */
@Component
public class ReferenceHospitalDataInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;
    private final HospitalCatalog referenceCatalog;

    /** Creates the reference-data initializer. */
    public ReferenceHospitalDataInitializer(JdbcTemplate jdbcTemplate, HospitalCatalog referenceCatalog) {
        this.jdbcTemplate = jdbcTemplate;
        this.referenceCatalog = referenceCatalog;
    }

    /** Inserts missing reference rows and preserves current inventory on subsequent starts. */
    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        for (Hospital hospital : referenceCatalog.findAll()) {
            jdbcTemplate.update("""
                    INSERT INTO hospital_inventory (hospital_id, name, latitude, longitude, available_beds)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT (hospital_id) DO NOTHING
                    """, hospital.id(), hospital.name(), hospital.latitude(), hospital.longitude(),
                    hospital.availableBeds());
            for (Specialty specialty : hospital.specialties()) {
                jdbcTemplate.update("""
                        INSERT INTO hospital_specialty (hospital_id, specialty)
                        VALUES (?, ?)
                        ON CONFLICT (hospital_id, specialty) DO NOTHING
                        """, hospital.id(), specialty.name());
            }
        }
    }
}
