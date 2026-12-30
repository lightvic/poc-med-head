package com.medhead.api.application.port.in;

/** Creates or replays an idempotent emergency bed reservation for an authenticated principal. */
public interface CreateEmergencyReservationUseCase {

    /**
     * Creates a reservation and its outbox event atomically, or returns a prior matching reservation.
     *
     * @param principal authenticated JWT subject
     * @param idempotencyKey opaque client-provided request key
     * @param command validated emergency request
     * @return the persisted reservation and replay status
     */
    EmergencyReservationResult create(String principal, String idempotencyKey,
            CreateEmergencyReservationCommand command);
}
