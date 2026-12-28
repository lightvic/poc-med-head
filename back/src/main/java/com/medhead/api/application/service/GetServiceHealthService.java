package com.medhead.api.application.service;

import java.util.Objects;

import com.medhead.api.application.port.in.GetServiceHealthUseCase;
import com.medhead.api.application.port.out.ServiceHealthProvider;
import com.medhead.api.domain.model.ServiceHealth;

public class GetServiceHealthService implements GetServiceHealthUseCase {

    private final ServiceHealthProvider serviceHealthProvider;

    public GetServiceHealthService(ServiceHealthProvider serviceHealthProvider) {
        this.serviceHealthProvider = Objects.requireNonNull(serviceHealthProvider);
    }

    @Override
    public ServiceHealth getServiceHealth() {
        return serviceHealthProvider.getServiceHealth();
    }
}
