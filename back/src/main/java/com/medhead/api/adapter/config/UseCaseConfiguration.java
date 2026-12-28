package com.medhead.api.adapter.config;

import com.medhead.api.application.port.in.GetServiceHealthUseCase;
import com.medhead.api.application.port.out.ServiceHealthProvider;
import com.medhead.api.application.service.GetServiceHealthService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UseCaseConfiguration {

    @Bean
    GetServiceHealthUseCase getServiceHealthUseCase(ServiceHealthProvider serviceHealthProvider) {
        return new GetServiceHealthService(serviceHealthProvider);
    }
}
