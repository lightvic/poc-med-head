package com.medhead.api.adapter.in.web;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.medhead.api.application.port.in.IdempotencyConflictException;
import com.medhead.api.application.port.in.NoEligibleHospitalException;

/** Converts reservation and request failures to the contract's RFC 9457 problem shape. */
@RestControllerAdvice
public class EmergencyReservationExceptionHandler {

    /** Maps malformed input and invalid idempotency headers to HTTP 400. */
    @ExceptionHandler({BadEmergencyRequestException.class, HttpMessageNotReadableException.class,
            HttpMediaTypeNotSupportedException.class})
    public ResponseEntity<ProblemResponse> badRequest(Exception exception) {
        return problem(HttpStatus.BAD_REQUEST, "Requête invalide",
                exception instanceof BadEmergencyRequestException
                        ? exception.getMessage() : "Le corps JSON ne peut pas être interprété.",
                "BAD_REQUEST");
    }

    /** Maps unsupported specialties and out-of-range coordinates to HTTP 422. */
    @ExceptionHandler({UnsupportedSpecialtyException.class, InvalidLocationException.class})
    public ResponseEntity<ProblemResponse> unprocessableRequest(RuntimeException exception) {
        String code = exception instanceof UnsupportedSpecialtyException
                ? "UNSUPPORTED_SPECIALTY" : "INVALID_LOCATION";
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Demande invalide", exception.getMessage(), code);
    }

    /** Maps a valid request without a matching free bed to HTTP 404. */
    @ExceptionHandler(NoEligibleHospitalException.class)
    public ResponseEntity<ProblemResponse> noEligibleHospital(NoEligibleHospitalException exception) {
        return problem(HttpStatus.NOT_FOUND, "Aucun hôpital éligible",
                "Aucun hôpital ne dispose actuellement d'un lit libre pour cette spécialité.",
                "NO_ELIGIBLE_HOSPITAL");
    }

    /** Maps a conflicting reuse of an idempotency key to HTTP 409. */
    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<ProblemResponse> idempotencyConflict(IdempotencyConflictException exception) {
        return problem(HttpStatus.CONFLICT, "Conflit de clé d'idempotence",
                "Cette clé est associée à une autre demande.", "IDEMPOTENCY_KEY_REUSED");
    }

    /** Maps persistence failures to the contract's retryable HTTP 503 response. */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ProblemResponse> storageUnavailable(DataAccessException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header("Retry-After", "1")
                .body(new ProblemResponse("about:blank", "Service indisponible", 503,
                        "Réessayer après le délai indiqué dans Retry-After.", "SERVICE_UNAVAILABLE"));
    }

    /** Maps an unavailable reservation dependency to a retryable HTTP 503 response. */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ProblemResponse> reservationUnavailable(IllegalStateException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header("Retry-After", "1")
                .body(new ProblemResponse("about:blank", "Service indisponible", 503,
                        "Réessayer après le délai indiqué dans Retry-After.", "SERVICE_UNAVAILABLE"));
    }

    private static ResponseEntity<ProblemResponse> problem(
            HttpStatus status, String title, String detail, String code) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(new ProblemResponse("about:blank", title, status.value(), detail, code));
    }
}
