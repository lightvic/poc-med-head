package com.medhead.api.adapter.in.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.medhead.api.adapter.out.postgres.KafkaOutboxPublisher;

/** Exercises the authenticated REST route against PostgreSQL and its transactional outbox. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class EmergencyReservationFlowIntegrationTest {

    private static final String ENDPOINT = "/api/v1/emergency-requests";
    private static final String PRINCIPAL = "nhs-principal-42";
    private static final String JWT_ISSUER = "https://issuer.test";
    private static final String CARDIOLOGY_BODY = """
            {"specialty":"CARDIOLOGY","location":{"latitude":51.5,"longitude":-0.1}}
            """;

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final RSAKey TEST_SIGNING_KEY = generateSigningKey();
    private static final HttpServer JWKS_SERVER = startJwksServer();
    private static final String ACCESS_TOKEN = createSignedToken();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private KafkaOutboxPublisher outboxPublisher;

    @MockitoBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("medhead.outbox.publisher.enabled", () -> "true");
        registry.add("medhead.outbox.publisher.poll-delay-ms", () -> "60000");
        registry.add("medhead.security.jwt.issuer-uri", () -> JWT_ISSUER);
        registry.add("medhead.security.jwt.jwk-set-uri",
                () -> "http://127.0.0.1:" + JWKS_SERVER.getAddress().getPort() + "/jwks");
    }

    @BeforeEach
    void resetDatabase() {
        jdbcTemplate.update("DELETE FROM reservation_outbox");
        jdbcTemplate.update("DELETE FROM emergency_reservation");
        jdbcTemplate.update("UPDATE hospital_inventory SET available_beds = CASE hospital_id "
                + "WHEN 'fred-brooks' THEN 2 WHEN 'julia-crusher' THEN 0 WHEN 'beverly-bashir' THEN 5 END");
    }

    @AfterAll
    static void stopJwksServer() {
        JWKS_SERVER.stop(0);
    }

    @Test
    void reservesFredAndPersistsTheReservationAndOutboxEvent() throws Exception {
        mockMvc.perform(authenticatedPost("first-key", CARDIOLOGY_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hospital.name").value("Fred Brooks"))
                .andExpect(jsonPath("$.availableBedsAfterReservation").value(1))
                .andExpect(header().string("Idempotency-Replayed", "false"));

        assertEquals(1, availableBeds("fred-brooks"));
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM emergency_reservation", Integer.class));
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM reservation_outbox", Integer.class));
        assertEquals("Fred Brooks", jdbcTemplate.queryForObject(
                "SELECT payload ->> 'hospitalName' FROM reservation_outbox", String.class));
    }

    @Test
    void replaysTheSameReservationAndRejectsAChangedBodyForTheSameKey() throws Exception {
        MvcResult first = mockMvc.perform(authenticatedPost("same-key", CARDIOLOGY_BODY))
                .andExpect(status().isCreated()).andReturn();
        String reservationId = objectMapper.readTree(first.getResponse().getContentAsString())
                .path("reservationId").asString();

        mockMvc.perform(authenticatedPost("same-key", CARDIOLOGY_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservationId").value(reservationId))
                .andExpect(header().string("Idempotency-Replayed", "true"));

        mockMvc.perform(authenticatedPost("same-key", """
                        {"specialty":"CARDIOLOGY","location":{"latitude":51.5,"longitude":-0.2}}
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));

        assertEquals(1, availableBeds("fred-brooks"));
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM emergency_reservation", Integer.class));
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM reservation_outbox", Integer.class));
    }

    @Test
    void reportsNoEligibleHospitalWithoutCreatingReservationOrOutboxEvent() throws Exception {
        jdbcTemplate.update("UPDATE hospital_inventory SET available_beds = 0");

        mockMvc.perform(authenticatedPost("no-bed-key", CARDIOLOGY_BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NO_ELIGIBLE_HOSPITAL"));

        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM emergency_reservation", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM reservation_outbox", Integer.class));
    }

    @Test
    void rejectsInvalidJwtSignaturesAndTokensWithoutASubject() throws Exception {
        String[] tokenParts = ACCESS_TOKEN.split("\\.");
        String signature = tokenParts[2];
        String alteredSignature = tokenParts[0] + "." + tokenParts[1] + "."
                + (signature.charAt(0) == 'a' ? 'b' : 'a') + signature.substring(1);
        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", "Bearer " + alteredSignature)
                        .header("Idempotency-Key", "invalid-signature-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CARDIOLOGY_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", "Bearer " + createSignedToken(null))
                        .header("Idempotency-Key", "missing-subject-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CARDIOLOGY_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void concurrentRequestsCannotReserveTheSameLastBed() throws Exception {
        jdbcTemplate.update("UPDATE hospital_inventory SET available_beds = 0");
        jdbcTemplate.update("UPDATE hospital_inventory SET available_beds = 1 WHERE hospital_id = 'fred-brooks'");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            Callable<Integer> requestOne = concurrentRequest("parallel-one", ready, start);
            Callable<Integer> requestTwo = concurrentRequest("parallel-two", ready, start);
            var first = executor.submit(requestOne);
            var second = executor.submit(requestTwo);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            List<Integer> statuses = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));

            assertEquals(1, statuses.stream().filter(code -> code == 201).count());
            assertEquals(1, statuses.stream().filter(code -> code == 404).count());
        }
        assertEquals(0, availableBeds("fred-brooks"));
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM emergency_reservation", Integer.class));
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM reservation_outbox", Integer.class));
    }

    @Test
    void concurrentReplaysWithTheSameIdempotencyKeyCreateOnlyOneReservationAndEvent() throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(concurrentRequest("parallel-same-key", ready, start));
            var second = executor.submit(concurrentRequest("parallel-same-key", ready, start));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            List<Integer> statuses = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));

            assertEquals(1, statuses.stream().filter(code -> code == 201).count());
            assertEquals(1, statuses.stream().filter(code -> code == 200).count());
        }

        assertEquals(1, availableBeds("fred-brooks"));
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM emergency_reservation", Integer.class));
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM reservation_outbox", Integer.class));
    }

    @Test
    void rollsBackTheBedAndReservationWhenTheOutboxWriteFails() throws Exception {
        jdbcTemplate.execute("""
                CREATE FUNCTION fail_outbox_insert() RETURNS trigger AS $$
                BEGIN RAISE EXCEPTION 'simulated outbox write failure'; END;
                $$ LANGUAGE plpgsql
                """);
        jdbcTemplate.execute("""
                CREATE TRIGGER fail_outbox_insert_trigger
                BEFORE INSERT ON reservation_outbox
                FOR EACH ROW EXECUTE FUNCTION fail_outbox_insert()
                """);

        try {
            mockMvc.perform(authenticatedPost("rollback-key", CARDIOLOGY_BODY))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(header().string("Retry-After", "1"))
                    .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
        } finally {
            jdbcTemplate.execute("DROP TRIGGER IF EXISTS fail_outbox_insert_trigger ON reservation_outbox");
            jdbcTemplate.execute("DROP FUNCTION IF EXISTS fail_outbox_insert()");
        }

        assertEquals(2, availableBeds("fred-brooks"));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM emergency_reservation", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM reservation_outbox", Integer.class));
    }

    @Test
    void publishesOutboxEventsOnlyAfterTheBrokerAcknowledges() throws Exception {
        UUID reservationId = createReservation("publish-key");
        String payload = jdbcTemplate.queryForObject(
                "SELECT payload::text FROM reservation_outbox WHERE event_id = ?", String.class, reservationId);
        when(kafkaTemplate.send("medhead.emergency-reservations", reservationId.toString(), payload))
                .thenReturn(CompletableFuture.completedFuture(null));

        outboxPublisher.publishPendingEvents();

        verify(kafkaTemplate).send("medhead.emergency-reservations", reservationId.toString(), payload);
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM reservation_outbox WHERE event_id = ? AND published_at IS NOT NULL",
                Integer.class, reservationId));
    }

    @Test
    void leavesOutboxEventsPendingWhenKafkaCannotAcknowledge() throws Exception {
        UUID reservationId = createReservation("broker-down-key");
        String payload = jdbcTemplate.queryForObject(
                "SELECT payload::text FROM reservation_outbox WHERE event_id = ?", String.class, reservationId);
        CompletableFuture<SendResult<String, String>> failedSend = new CompletableFuture<>();
        failedSend.completeExceptionally(new IllegalStateException("broker unavailable"));
        when(kafkaTemplate.send("medhead.emergency-reservations", reservationId.toString(), payload))
                .thenReturn(failedSend);

        outboxPublisher.publishPendingEvents();

        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM reservation_outbox WHERE event_id = ? AND published_at IS NULL",
                Integer.class, reservationId));
    }

    @Test
    void concurrentOutboxPublishersDoNotSendTheSameLockedEventTwice() throws Exception {
        UUID reservationId = createReservation("parallel-publisher-key");
        String payload = jdbcTemplate.queryForObject(
                "SELECT payload::text FROM reservation_outbox WHERE event_id = ?", String.class, reservationId);
        CountDownLatch sendStarted = new CountDownLatch(1);
        CompletableFuture<SendResult<String, String>> brokerAcknowledgement = new CompletableFuture<>();
        when(kafkaTemplate.send("medhead.emergency-reservations", reservationId.toString(), payload))
                .thenAnswer(invocation -> {
                    sendStarted.countDown();
                    return brokerAcknowledgement;
                });

        try (var executor = Executors.newSingleThreadExecutor()) {
            var firstPublisher = executor.submit(outboxPublisher::publishPendingEvents);
            assertTrue(sendStarted.await(5, TimeUnit.SECONDS));

            outboxPublisher.publishPendingEvents();

            verify(kafkaTemplate, times(1))
                    .send("medhead.emergency-reservations", reservationId.toString(), payload);
            assertEquals(1, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM reservation_outbox WHERE event_id = ? AND published_at IS NULL",
                    Integer.class, reservationId));

            brokerAcknowledgement.complete(null);
            firstPublisher.get(10, TimeUnit.SECONDS);
        }

        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM reservation_outbox WHERE event_id = ? AND published_at IS NOT NULL",
                Integer.class, reservationId));
    }

    private UUID createReservation(String key) throws Exception {
        MvcResult result = mockMvc.perform(authenticatedPost(key, CARDIOLOGY_BODY))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString())
                .path("reservationId").asString());
    }

    private Callable<Integer> concurrentRequest(String key, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            ready.countDown();
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Concurrent REST requests were not released");
            }
            return mockMvc.perform(authenticatedPost(key, CARDIOLOGY_BODY)).andReturn().getResponse().getStatus();
        };
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder authenticatedPost(
            String key, String body) {
        return post(ENDPOINT)
                .header("Authorization", "Bearer " + ACCESS_TOKEN)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static RSAKey generateSigningKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("b5-test-key").generate();
        } catch (Exception keyGenerationFailure) {
            throw new ExceptionInInitializerError(keyGenerationFailure);
        }
    }

    private static HttpServer startJwksServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            byte[] jwks = new JWKSet(TEST_SIGNING_KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            server.createContext("/jwks", exchange -> {
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, jwks.length);
                exchange.getResponseBody().write(jwks);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException serverFailure) {
            throw new ExceptionInInitializerError(serverFailure);
        }
    }

    private static String createSignedToken() {
        return createSignedToken(PRINCIPAL);
    }

    private static String createSignedToken(String subject) {
        JWKSource<SecurityContext> keys = new ImmutableJWKSet<>(new JWKSet(TEST_SIGNING_KEY));
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(keys);
        java.time.Instant now = java.time.Instant.now();
        JwtClaimsSet.Builder claimBuilder = JwtClaimsSet.builder()
                .issuer(JWT_ISSUER).issuedAt(now).expiresAt(now.plusSeconds(300));
        if (subject != null) {
            claimBuilder.subject(subject);
        }
        JwtClaimsSet claims = claimBuilder.build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId("b5-test-key").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private int availableBeds(String hospitalId) {
        return jdbcTemplate.queryForObject(
                "SELECT available_beds FROM hospital_inventory WHERE hospital_id = ?", Integer.class, hospitalId);
    }

}
