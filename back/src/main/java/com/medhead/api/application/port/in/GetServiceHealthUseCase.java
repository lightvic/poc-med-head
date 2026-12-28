package com.medhead.api.application.port.in;

import com.medhead.api.domain.model.ServiceHealth;

public interface GetServiceHealthUseCase {

    ServiceHealth getServiceHealth();
}
