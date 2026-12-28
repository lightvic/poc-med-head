package com.medhead.api.adapter.in.web;

import com.medhead.api.application.port.in.GetServiceHealthUseCase;
import com.medhead.api.domain.model.ServiceHealth;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class HealthController {

    private final GetServiceHealthUseCase getServiceHealthUseCase;

    public HealthController(GetServiceHealthUseCase getServiceHealthUseCase) {
        this.getServiceHealthUseCase = getServiceHealthUseCase;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        ServiceHealth serviceHealth = getServiceHealthUseCase.getServiceHealth();
        return new HealthResponse(serviceHealth.status().name(), serviceHealth.service());
    }
}
