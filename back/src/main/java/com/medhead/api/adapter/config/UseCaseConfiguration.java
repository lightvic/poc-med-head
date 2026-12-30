package com.medhead.api.adapter.config;

import com.medhead.api.application.port.in.GetServiceHealthUseCase;
import com.medhead.api.application.port.in.SelectHospitalUseCase;
import com.medhead.api.application.port.in.CreateEmergencyReservationUseCase;
import com.medhead.api.application.port.out.EmergencyReservationRepository;
import com.medhead.api.application.port.out.HospitalCatalog;
import com.medhead.api.application.port.out.ServiceHealthProvider;
import com.medhead.api.application.service.CreateEmergencyReservationService;
import com.medhead.api.application.service.GetServiceHealthService;
import com.medhead.api.application.service.SelectHospitalService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
public class UseCaseConfiguration {

    @Bean
    GetServiceHealthUseCase getServiceHealthUseCase(ServiceHealthProvider serviceHealthProvider) {
        return new GetServiceHealthService(serviceHealthProvider);
    }

    @Bean
    SelectHospitalUseCase selectHospitalUseCase(HospitalCatalog hospitalCatalog) {
        return new SelectHospitalService(hospitalCatalog);
    }

    @Bean
    CreateEmergencyReservationUseCase createEmergencyReservationUseCase(
            EmergencyReservationRepository repository, PlatformTransactionManager transactionManager) {
        CreateEmergencyReservationService service = new CreateEmergencyReservationService(repository);
        return new TransactionalEmergencyReservationUseCase(service, new TransactionTemplate(transactionManager));
    }
}
