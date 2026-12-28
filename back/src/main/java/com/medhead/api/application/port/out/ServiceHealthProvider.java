package com.medhead.api.application.port.out;

import com.medhead.api.domain.model.ServiceHealth;

public interface ServiceHealthProvider {

    ServiceHealth getServiceHealth();
}
