package com.medhead.api.application.service;

import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

import com.medhead.api.application.port.out.ServiceHealthProvider;
import com.medhead.api.domain.model.HealthState;
import com.medhead.api.domain.model.ServiceHealth;

class GetServiceHealthServiceTest {

    @Test
    void returnsHealthReportedByProvider() {
        ServiceHealth expected = new ServiceHealth("medhead-api", HealthState.UP);
        ServiceHealthProvider provider = () -> expected;

        ServiceHealth actual = new GetServiceHealthService(provider).getServiceHealth();

        assertSame(expected, actual);
    }
}
