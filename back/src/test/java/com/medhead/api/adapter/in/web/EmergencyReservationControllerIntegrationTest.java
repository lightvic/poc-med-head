package com.medhead.api.adapter.in.web;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.medhead.api.application.port.in.CreateEmergencyReservationUseCase;
import com.medhead.api.application.port.in.CreateEmergencyReservationCommand;
import com.medhead.api.application.port.in.EmergencyReservationResult;
import com.medhead.api.application.port.in.NoEligibleHospitalException;
import com.medhead.api.application.port.in.IdempotencyConflictException;
import com.medhead.api.domain.model.Hospital;
import com.medhead.api.domain.model.Reservation;
import com.medhead.api.domain.model.Specialty;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class EmergencyReservationControllerIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("medhead.outbox.publisher.enabled", () -> "false");
    }

    private static final String ENDPOINT = "/api/v1/emergency-requests";
    private static final String IDEMPOTENCY_KEY = "integration-test-request-1";
    private static final UUID RESERVATION_ID = UUID.fromString("6cb3f4c8-a62d-4a7c-ae7f-3d4f62fc0ef7");
    private static final Instant RESERVED_AT = Instant.parse("2026-12-29T12:00:00Z");
    private static final Hospital FRED_BROOKS = new Hospital(
            "fred-brooks", "Fred Brooks", 51.5, -0.1, 2,
            Set.of(Specialty.CARDIOLOGY, Specialty.CLINICAL_IMMUNOLOGY));

    @Autowired
    private MockMvc mockMvc;

    @Value("${server.ssl.enabled}")
    private boolean httpsEnabled;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private CreateEmergencyReservationUseCase createReservation;

    @BeforeEach
    void configureJwtDecoder() {
        when(jwtDecoder.decode("test-jwt")).thenReturn(Jwt.withTokenValue("test-jwt")
                .header("alg", "RS256")
                .subject("nhs-principal-42")
                .build());
    }

    @Test
    void requiresAValidBearerJwt() throws Exception {
        mockMvc.perform(post(ENDPOINT)
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        verifyNoInteractions(createReservation);
    }

    @Test
    void enablesHttpsByDefault() {
        assertTrue(httpsEnabled);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void doesNotLogBearerTokensOrRequestContent(CapturedOutput output) throws Exception {
        String token = "sensitive-synthetic-bearer-token";
        String bodyMarker = "sensitive-request-body-marker";
        when(jwtDecoder.decode(token)).thenThrow(new BadJwtException("Invalid signature"));

        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"privateValue\":\"" + bodyMarker + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        assertFalse(output.getAll().contains(token));
        assertFalse(output.getAll().contains(bodyMarker));
        verifyNoInteractions(createReservation);
    }

    @Test
    void rejectsAnInvalidJwtSignatureAsUnauthenticated() throws Exception {
        when(jwtDecoder.decode("invalid-jwt")).thenThrow(new BadJwtException("Invalid signature"));

        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", "Bearer invalid-jwt")
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        verifyNoInteractions(createReservation);
    }

    @Test
    void createsReservationFromTheContractRequest() throws Exception {
        when(createReservation.create(eq("nhs-principal-42"), eq(IDEMPOTENCY_KEY), any()))
                .thenReturn(result(false));

        mockMvc.perform(authenticatedPost(validBody()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotency-Replayed", "false"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.reservationId").value(RESERVATION_ID.toString()))
                .andExpect(jsonPath("$.hospital.id").value("fred-brooks"))
                .andExpect(jsonPath("$.hospital.name").value("Fred Brooks"))
                .andExpect(jsonPath("$.specialty").value("CARDIOLOGY"))
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.reservedAt").value("2026-12-29T12:00:00Z"))
                .andExpect(jsonPath("$.availableBedsAfterReservation").value(1));

        verify(createReservation).create(eq("nhs-principal-42"), eq(IDEMPOTENCY_KEY),
                eq(new CreateEmergencyReservationCommand(Specialty.CARDIOLOGY, 51.5, -0.1)));
    }

    @Test
    void returnsTheOriginalReservationWhenTheRequestIsReplayed() throws Exception {
        when(createReservation.create(eq("nhs-principal-42"), eq(IDEMPOTENCY_KEY), any()))
                .thenReturn(result(true));

        mockMvc.perform(authenticatedPost(validBody()))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed", "true"))
                .andExpect(jsonPath("$.reservationId").value(RESERVATION_ID.toString()));
    }

    @Test
    void rejectsUnknownSpecialtiesWithUnprocessableEntity() throws Exception {
        mockMvc.perform(authenticatedPost("""
                {"specialty":"MADE_UP","location":{"latitude":51.5,"longitude":-0.1}}
                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_SPECIALTY"));

        verifyNoInteractions(createReservation);
    }

    @Test
    void rejectsOutOfRangeCoordinatesWithUnprocessableEntity() throws Exception {
        mockMvc.perform(authenticatedPost("""
                {"specialty":"CARDIOLOGY","location":{"latitude":91,"longitude":-0.1}}
                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_LOCATION"));

        verifyNoInteractions(createReservation);
    }

    @Test
    void rejectsMalformedBodiesAndMissingIdempotencyKeys() throws Exception {
        mockMvc.perform(authenticatedPost("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", "Bearer test-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        verifyNoInteractions(createReservation);
    }

    @Test
    void rejectsUnknownRequestPropertiesAndAllowsAnyNonEmptyOpaqueKey() throws Exception {
        mockMvc.perform(authenticatedPost("""
                {"specialty":"CARDIOLOGY","location":{"latitude":51.5,"longitude":-0.1},"patientId":"x"}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        when(createReservation.create(eq("nhs-principal-42"), eq(" "), any())).thenReturn(result(false));
        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", "Bearer test-jwt")
                        .header("Idempotency-Key", " ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isCreated());
    }

    @Test
    void mapsNoEligibleHospitalAndIdempotencyConflictsToContractProblems() throws Exception {
        when(createReservation.create(eq("nhs-principal-42"), eq(IDEMPOTENCY_KEY), any()))
                .thenThrow(new NoEligibleHospitalException());
        mockMvc.perform(authenticatedPost(validBody()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NO_ELIGIBLE_HOSPITAL"));

        when(createReservation.create(eq("nhs-principal-42"), eq(IDEMPOTENCY_KEY), any()))
                .thenThrow(new IdempotencyConflictException());
        mockMvc.perform(authenticatedPost(validBody()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder authenticatedPost(String body) {
        return post(ENDPOINT)
                .header("Authorization", "Bearer test-jwt")
                .header("Idempotency-Key", IDEMPOTENCY_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static String validBody() {
        return """
                {"specialty":"CARDIOLOGY","location":{"latitude":51.5,"longitude":-0.1}}
                """;
    }

    private static EmergencyReservationResult result(boolean replayed) {
        return new EmergencyReservationResult(
                new Reservation(RESERVATION_ID, FRED_BROOKS, Specialty.CARDIOLOGY, RESERVED_AT, 1), replayed);
    }
}
