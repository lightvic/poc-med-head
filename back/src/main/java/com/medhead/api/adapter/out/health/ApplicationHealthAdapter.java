package com.medhead.api.adapter.out.health;

import com.medhead.api.application.port.out.ServiceHealthProvider;
import com.medhead.api.domain.model.HealthState;
import com.medhead.api.domain.model.ServiceHealth;
import org.springframework.stereotype.Component;

@Component
public class ApplicationHealthAdapter implements ServiceHealthProvider {

    @Override
    public ServiceHealth getServiceHealth() {
        return new ServiceHealth("medhead-api", HealthState.UP);
    }
}
