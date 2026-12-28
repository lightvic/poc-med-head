package com.medhead.api.domain.model;

import java.util.Objects;

public record ServiceHealth(String service, HealthState status) {

    public ServiceHealth {
        Objects.requireNonNull(service, "service must not be null");
        Objects.requireNonNull(status, "status must not be null");
    }
}
