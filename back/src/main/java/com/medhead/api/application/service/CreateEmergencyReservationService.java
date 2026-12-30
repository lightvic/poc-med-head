package com.medhead.api.application.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.medhead.api.application.port.in.CreateEmergencyReservationCommand;
import com.medhead.api.application.port.in.CreateEmergencyReservationUseCase;
import com.medhead.api.application.port.in.EmergencyReservationResult;
import com.medhead.api.application.port.in.IdempotencyConflictException;
import com.medhead.api.application.port.in.NoEligibleHospitalException;
import com.medhead.api.application.port.out.EmergencyReservationRecord;
import com.medhead.api.application.port.out.EmergencyReservationRepository;
import com.medhead.api.domain.model.Hospital;
import com.medhead.api.domain.model.Reservation;
import com.medhead.api.domain.service.NearestHospitalSelector;

/** Coordinates idempotency, hospital selection, bed allocation, and transactional outbox storage. */
public final class CreateEmergencyReservationService implements CreateEmergencyReservationUseCase {

    private final EmergencyReservationRepository repository;
    private final NearestHospitalSelector selector;

    /** Creates the use case with persistence and the domain hospital selector. */
    public CreateEmergencyReservationService(EmergencyReservationRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository must not be null");
        this.selector = new NearestHospitalSelector();
    }

    /** {@inheritDoc} */
    @Override
    public EmergencyReservationResult create(
            String principal, String idempotencyKey, CreateEmergencyReservationCommand command) {
        Objects.requireNonNull(principal, "principal must not be null");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey must not be null");
        Objects.requireNonNull(command, "command must not be null");
        repository.lockIdempotencyKey(principal, idempotencyKey);

        String fingerprint = fingerprint(command);
        Optional<EmergencyReservationRecord> existing = repository.findByIdempotencyKey(principal, idempotencyKey);
        if (existing.isPresent()) {
            if (!existing.orElseThrow().requestFingerprint().equals(fingerprint)) {
                throw new IdempotencyConflictException();
            }
            return new EmergencyReservationResult(existing.orElseThrow().reservation(), true);
        }

        List<Hospital> eligible = repository.findEligibleHospitalsForUpdate(command.specialty());
        Hospital selected = selector.selectNearestEligible(
                eligible, command.specialty(), command.latitude(), command.longitude())
                .orElseThrow(NoEligibleHospitalException::new);
        if (!repository.reserveBed(selected.id())) {
            throw new IllegalStateException("Locked hospital inventory changed before bed allocation");
        }

        Reservation reservation = new Reservation(
                UUID.randomUUID(), selected, command.specialty(), java.time.Instant.now(), selected.availableBeds() - 1);
        repository.saveReservation(principal, idempotencyKey, fingerprint, reservation);
        repository.saveOutboxEvent(reservation);
        return new EmergencyReservationResult(reservation, false);
    }

    private static String fingerprint(CreateEmergencyReservationCommand command) {
        String canonical = command.specialty().name() + "|" + Double.toString(command.latitude())
                + "|" + Double.toString(command.longitude());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is not available", impossible);
        }
    }
}
