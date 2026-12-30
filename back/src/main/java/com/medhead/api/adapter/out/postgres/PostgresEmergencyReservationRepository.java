package com.medhead.api.adapter.out.postgres;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.medhead.api.application.port.out.EmergencyReservationRecord;
import com.medhead.api.application.port.out.EmergencyReservationRepository;
import com.medhead.api.domain.model.Hospital;
import com.medhead.api.domain.model.Reservation;
import com.medhead.api.domain.model.Specialty;

/** PostgreSQL adapter that persists bed inventory, idempotency results, and outbox events. */
@Repository
public class PostgresEmergencyReservationRepository implements EmergencyReservationRepository {

    private static final RowMapper<Hospital> HOSPITAL_ROW_MAPPER = (row, rowNumber) -> new Hospital(
            row.getString("hospital_id"),
            row.getString("name"),
            row.getDouble("latitude"),
            row.getDouble("longitude"),
            row.getInt("available_beds"),
            Set.of(Specialty.valueOf(row.getString("specialty"))));

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    /** Creates the PostgreSQL persistence adapter. */
    public PostgresEmergencyReservationRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    /** {@inheritDoc} */
    @Override
    public void lockIdempotencyKey(String principal, String idempotencyKey) {
        String scopedKey = principal + ":" + idempotencyKey;
        jdbcTemplate.query("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", resultSet -> { }, scopedKey);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<EmergencyReservationRecord> findByIdempotencyKey(String principal, String idempotencyKey) {
        String sql = """
                SELECT r.request_fingerprint, r.reservation_id, r.specialty, r.reserved_at,
                       r.available_beds_after_reservation, h.hospital_id, h.name,
                       h.latitude, h.longitude
                  FROM emergency_reservation r
                  JOIN hospital_inventory h ON h.hospital_id = r.hospital_id
                 WHERE r.principal = ? AND r.idempotency_key = ?
                """;
        List<EmergencyReservationRecord> records = jdbcTemplate.query(sql, (row, rowNumber) -> {
            Specialty specialty = Specialty.valueOf(row.getString("specialty"));
            Hospital hospital = new Hospital(
                    row.getString("hospital_id"), row.getString("name"),
                    row.getDouble("latitude"), row.getDouble("longitude"),
                    row.getInt("available_beds_after_reservation"), Set.of(specialty));
            Reservation reservation = new Reservation(
                    row.getObject("reservation_id", java.util.UUID.class),
                    hospital, specialty, row.getTimestamp("reserved_at").toInstant(),
                    row.getInt("available_beds_after_reservation"));
            return new EmergencyReservationRecord(row.getString("request_fingerprint").trim(), reservation);
        }, principal, idempotencyKey);
        return records.stream().findFirst();
    }

    /** {@inheritDoc} */
    @Override
    public List<Hospital> findEligibleHospitalsForUpdate(Specialty specialty) {
        String sql = """
                SELECT h.hospital_id, h.name, h.latitude, h.longitude, h.available_beds, hs.specialty
                  FROM hospital_inventory h
                  JOIN hospital_specialty hs ON hs.hospital_id = h.hospital_id
                 WHERE hs.specialty = ? AND h.available_beds > 0
                 ORDER BY h.hospital_id
                 FOR UPDATE OF h
                """;
        return jdbcTemplate.query(sql, HOSPITAL_ROW_MAPPER, specialty.name());
    }

    /** {@inheritDoc} */
    @Override
    public boolean reserveBed(String hospitalId) {
        return jdbcTemplate.update("""
                UPDATE hospital_inventory
                   SET available_beds = available_beds - 1
                 WHERE hospital_id = ? AND available_beds > 0
                """, hospitalId) == 1;
    }

    /** {@inheritDoc} */
    @Override
    public void saveReservation(
            String principal, String idempotencyKey, String fingerprint, Reservation reservation) {
        jdbcTemplate.update("""
                INSERT INTO emergency_reservation (
                    reservation_id, principal, idempotency_key, request_fingerprint,
                    hospital_id, specialty, reserved_at, available_beds_after_reservation)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                reservation.id(), principal, idempotencyKey, fingerprint,
                reservation.hospital().id(), reservation.specialty().name(),
                Timestamp.from(reservation.reservedAt()), reservation.availableBedsAfterReservation());
    }

    /** {@inheritDoc} */
    @Override
    public void saveOutboxEvent(Reservation reservation) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(new ReservationEvent(
                    reservation.id(), reservation.hospital().id(), reservation.hospital().name(),
                    reservation.specialty(), reservation.reservedAt(),
                    reservation.availableBedsAfterReservation()));
        } catch (JacksonException serializationFailure) {
            throw new IllegalStateException("Could not serialize the reservation outbox event", serializationFailure);
        }
        jdbcTemplate.update("""
                INSERT INTO reservation_outbox (event_id, event_type, aggregate_id, payload, created_at)
                VALUES (?, 'BED_RESERVED', ?, ?::jsonb, ?)
                """, reservation.id(), reservation.id(), payload, Timestamp.from(reservation.reservedAt()));
    }

    private record ReservationEvent(
            java.util.UUID reservationId,
            String hospitalId,
            String hospitalName,
            Specialty specialty,
            java.time.Instant reservedAt,
            int availableBedsAfterReservation) {
    }
}
