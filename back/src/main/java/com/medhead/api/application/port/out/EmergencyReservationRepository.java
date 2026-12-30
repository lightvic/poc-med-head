package com.medhead.api.application.port.out;

import java.util.List;
import java.util.Optional;

import com.medhead.api.domain.model.Reservation;
import com.medhead.api.domain.model.Hospital;
import com.medhead.api.domain.model.Specialty;

/** Persistence operations required by the atomic emergency reservation use case. */
public interface EmergencyReservationRepository {

    /** Serializes requests using the same principal and idempotency key in the active transaction. */
    void lockIdempotencyKey(String principal, String idempotencyKey);

    /** Finds an earlier reservation associated with a principal and idempotency key. */
    Optional<EmergencyReservationRecord> findByIdempotencyKey(String principal, String idempotencyKey);

    /** Returns eligible inventory rows locked until the surrounding transaction completes. */
    List<Hospital> findEligibleHospitalsForUpdate(Specialty specialty);

    /** Atomically consumes one available bed; returns false if inventory changed unexpectedly. */
    boolean reserveBed(String hospitalId);

    /** Stores reservation and idempotency data. */
    void saveReservation(String principal, String idempotencyKey, String fingerprint, Reservation reservation);

    /** Stores the reservation event in the transactional outbox. */
    void saveOutboxEvent(Reservation reservation);
}
