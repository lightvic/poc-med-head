package com.medhead.api.adapter.in.web;

import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.JsonNode;
import com.medhead.api.application.port.in.CreateEmergencyReservationCommand;
import com.medhead.api.application.port.in.CreateEmergencyReservationUseCase;
import com.medhead.api.application.port.in.EmergencyReservationResult;
import com.medhead.api.domain.model.Reservation;
import com.medhead.api.domain.model.Specialty;

/** REST adapter for creating authenticated emergency bed reservations. */
@RestController
@RequestMapping("/api/v1/emergency-requests")
public class EmergencyReservationController {

    private static final Set<String> REQUEST_FIELDS = Set.of("specialty", "location");
    private static final Set<String> LOCATION_FIELDS = Set.of("latitude", "longitude");

    private final CreateEmergencyReservationUseCase createReservation;

    /** Creates the controller backed by the emergency reservation use case. */
    public EmergencyReservationController(CreateEmergencyReservationUseCase createReservation) {
        this.createReservation = createReservation;
    }

    /** Validates and reserves the closest eligible hospital for an authenticated request. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EmergencyReservationResponse> create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody JsonNode body,
            Authentication authentication) {
        if (idempotencyKey == null || idempotencyKey.isEmpty() || idempotencyKey.length() > 128) {
            throw new BadEmergencyRequestException("Clé d'idempotence requise ou invalide.");
        }

        CreateEmergencyReservationCommand command = parseRequest(body);
        EmergencyReservationResult result = createReservation.create(
                authentication.getName(), idempotencyKey, command);
        EmergencyReservationResponse response = toResponse(result.reservation());
        HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Replayed", Boolean.toString(result.replayed()))
                .body(response);
    }

    private static CreateEmergencyReservationCommand parseRequest(JsonNode body) {
        if (body == null || !body.isObject() || !hasExactly(body, REQUEST_FIELDS)) {
            throw new BadEmergencyRequestException("Le corps doit contenir specialty et location.");
        }

        JsonNode specialtyNode = body.get("specialty");
        if (!specialtyNode.isTextual()) {
            throw new BadEmergencyRequestException("La spécialité doit être une chaîne de caractères.");
        }
        Specialty specialty;
        try {
            specialty = Specialty.valueOf(specialtyNode.textValue());
        } catch (IllegalArgumentException unsupported) {
            throw new UnsupportedSpecialtyException();
        }

        JsonNode location = body.get("location");
        if (!location.isObject() || !hasExactly(location, LOCATION_FIELDS)) {
            throw new BadEmergencyRequestException("La position doit contenir latitude et longitude.");
        }
        JsonNode latitude = location.get("latitude");
        JsonNode longitude = location.get("longitude");
        if (!latitude.isNumber() || !longitude.isNumber()) {
            throw new BadEmergencyRequestException("Latitude et longitude doivent être numériques.");
        }

        double latitudeValue = latitude.doubleValue();
        double longitudeValue = longitude.doubleValue();
        if (!Double.isFinite(latitudeValue) || latitudeValue < -90 || latitudeValue > 90
                || !Double.isFinite(longitudeValue) || longitudeValue < -180 || longitudeValue > 180) {
            throw new InvalidLocationException();
        }
        return new CreateEmergencyReservationCommand(specialty, latitudeValue, longitudeValue);
    }

    private static boolean hasExactly(JsonNode object, Set<String> fieldNames) {
        if (object.size() != fieldNames.size()) {
            return false;
        }
        for (String fieldName : fieldNames) {
            if (!object.has(fieldName)) {
                return false;
            }
        }
        return true;
    }

    private static EmergencyReservationResponse toResponse(Reservation reservation) {
        return new EmergencyReservationResponse(
                reservation.id(),
                new EmergencyReservationResponse.HospitalReference(
                        reservation.hospital().id(), reservation.hospital().name()),
                reservation.specialty(),
                "RESERVED",
                reservation.reservedAt(),
                reservation.availableBedsAfterReservation());
    }
}
