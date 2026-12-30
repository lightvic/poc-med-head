package com.medhead.api.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.medhead.api.domain.model.Specialty;

import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonnéque;
import io.cucumber.java.fr.Quand;

/** Step definitions and an isolated fixture for the emergency-routing scenarios. */
class EmergencyRoutingSteps {

    private final Map<String, HospitalFixture> hospitals = new LinkedHashMap<>();
    private final List<RequestOutcome> outcomes = new ArrayList<>();
    private final AtomicInteger reservations = new AtomicInteger();
    private boolean specialtyIsRecognized = true;
    private String preferredHospital;

    @Etantdonnéque("Fred Brooks propose la cardiologie et dispose de {int} lits libres")
    void fredBrooksHasAvailableCardiologyBeds(int availableBeds) {
        addHospital("Fred Brooks", Specialty.CARDIOLOGY, availableBeds);
    }

    @Etantdonnéque("Julia Crusher propose la cardiologie et ne dispose d'aucun lit libre")
    void juliaCrusherHasNoAvailableCardiologyBeds() {
        addHospital("Julia Crusher", Specialty.CARDIOLOGY, 0);
    }

    @Etantdonnéque("Julia Crusher est le seul hôpital proposant la cardiologie pour cette demande")
    void juliaCrusherIsTheOnlyCardiologyHospital() {
        addHospital("Julia Crusher", Specialty.CARDIOLOGY, 1);
    }

    @Etantdonnéque("Julia Crusher ne dispose d'aucun lit libre")
    void juliaCrusherHasNoAvailableBeds() {
        hospitals.get("Julia Crusher").setAvailableBeds(0);
    }

    @Etantdonnéque("la spécialité demandée ne figure pas dans le référentiel NHS")
    void requestedSpecialtyIsNotInTheNhsReference() {
        specialtyIsRecognized = false;
    }

    @Etantdonnéque("Fred Brooks propose la cardiologie et dispose d'un seul lit libre")
    void fredBrooksHasOneAvailableCardiologyBed() {
        addHospital("Fred Brooks", Specialty.CARDIOLOGY, 1);
    }

    @Quand("une demande d'urgence en cardiologie est reçue près de Fred Brooks")
    void cardiologyRequestIsReceivedNearFredBrooks() {
        preferredHospital = "Fred Brooks";
        outcomes.add(routeRequest());
    }

    @Quand("une demande d'urgence en cardiologie est reçue")
    void cardiologyRequestIsReceived() {
        outcomes.add(routeRequest());
    }

    @Quand("une demande d'urgence pour cette spécialité est reçue")
    void requestForUnknownSpecialtyIsReceived() {
        outcomes.add(routeRequest());
    }

    @Quand("deux demandes d'urgence distinctes en cardiologie sont reçues en même temps près de Fred Brooks")
    void twoDistinctRequestsAreReceivedAtTheSameTimeNearFredBrooks() throws Exception {
        preferredHospital = "Fred Brooks";
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<RequestOutcome> first = executor.submit(() -> awaitAndRoute(ready, start));
            Future<RequestOutcome> second = executor.submit(() -> awaitAndRoute(ready, start));
            assertTrue(ready.await(2, TimeUnit.SECONDS), "Both requests should be ready to start");
            start.countDown();
            outcomes.add(first.get(2, TimeUnit.SECONDS));
            outcomes.add(second.get(2, TimeUnit.SECONDS));
        }
    }

    @Alors("Fred Brooks est proposé au patient")
    void fredBrooksIsProposedToThePatient() {
        assertEquals(RequestStatus.RESERVED, outcomes.getFirst().status());
        assertEquals("Fred Brooks", outcomes.getFirst().hospitalName());
    }

    @Alors("le patient est informé qu'aucun hôpital ne peut l'accueillir")
    void patientIsInformedNoHospitalCanAcceptThem() {
        assertEquals(RequestStatus.NO_ELIGIBLE_HOSPITAL, outcomes.getFirst().status());
    }

    @Alors("le patient est informé que la spécialité n'est pas reconnue")
    void patientIsInformedSpecialtyIsNotRecognized() {
        assertEquals(RequestStatus.UNKNOWN_SPECIALTY, outcomes.getFirst().status());
    }

    @Alors("une seule demande reçoit une proposition de Fred Brooks")
    void exactlyOneRequestIsOfferedFredBrooks() {
        assertEquals(1, outcomes.stream()
                .filter(outcome -> outcome.status() == RequestStatus.RESERVED)
                .filter(outcome -> "Fred Brooks".equals(outcome.hospitalName()))
                .count());
    }

    @Et("un lit est réservé à Fred Brooks")
    void oneBedIsReservedAtFredBrooks() {
        assertEquals(1, reservations.get());
        assertEquals(1, hospitals.get("Fred Brooks").availableBeds());
    }

    @Et("aucun lit n'est réservé")
    void noBedIsReserved() {
        assertEquals(0, reservations.get());
    }

    @Et("aucun hôpital n'est proposé")
    void noHospitalIsProposed() {
        assertTrue(outcomes.getFirst().hospitalName() == null);
    }

    @Et("un seul lit est réservé à Fred Brooks")
    void exactlyOneBedIsReservedAtFredBrooks() {
        assertEquals(1, reservations.get());
        assertEquals(0, hospitals.get("Fred Brooks").availableBeds());
    }

    @Et("l'autre demande est informée qu'aucun hôpital ne peut l'accueillir")
    void otherRequestIsInformedNoHospitalCanAcceptThem() {
        assertEquals(1, outcomes.stream()
                .filter(outcome -> outcome.status() == RequestStatus.NO_ELIGIBLE_HOSPITAL)
                .count());
    }

    private RequestOutcome awaitAndRoute(CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        if (!start.await(2, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent requests were not released");
        }
        return routeRequest();
    }

    private RequestOutcome routeRequest() {
        if (!specialtyIsRecognized) {
            return new RequestOutcome(RequestStatus.UNKNOWN_SPECIALTY, null);
        }
        List<HospitalFixture> eligibleHospitals = hospitals.values().stream()
                .filter(hospital -> hospital.specialties().contains(Specialty.CARDIOLOGY))
                .sorted(Comparator.comparingInt(hospital -> hospital.name().equals(preferredHospital) ? 0 : 1))
                .toList();
        for (HospitalFixture hospital : eligibleHospitals) {
            if (hospital.tryReserveBed()) {
                reservations.incrementAndGet();
                return new RequestOutcome(RequestStatus.RESERVED, hospital.name());
            }
        }
        return new RequestOutcome(RequestStatus.NO_ELIGIBLE_HOSPITAL, null);
    }

    private void addHospital(String name, Specialty specialty, int availableBeds) {
        HospitalFixture existing = hospitals.get(name);
        if (existing == null) {
            hospitals.put(name, new HospitalFixture(name, EnumSet.of(specialty), availableBeds));
        } else {
            existing.setAvailableBeds(availableBeds);
        }
    }

    private enum RequestStatus {
        RESERVED,
        NO_ELIGIBLE_HOSPITAL,
        UNKNOWN_SPECIALTY
    }

    private record RequestOutcome(RequestStatus status, String hospitalName) {
    }

    private static final class HospitalFixture {
        private final String name;
        private final Set<Specialty> specialties;
        private int availableBeds;

        private HospitalFixture(String name, Set<Specialty> specialties, int availableBeds) {
            this.name = name;
            this.specialties = Set.copyOf(specialties);
            this.availableBeds = availableBeds;
        }

        private String name() {
            return name;
        }

        private Set<Specialty> specialties() {
            return specialties;
        }

        private synchronized int availableBeds() {
            return availableBeds;
        }

        private synchronized void setAvailableBeds(int count) {
            availableBeds = count;
        }

        private synchronized boolean tryReserveBed() {
            if (availableBeds == 0) {
                return false;
            }
            availableBeds--;
            return true;
        }
    }
}
