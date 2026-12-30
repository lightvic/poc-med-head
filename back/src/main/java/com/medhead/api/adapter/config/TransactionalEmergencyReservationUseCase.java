package com.medhead.api.adapter.config;

import org.springframework.transaction.support.TransactionTemplate;

import com.medhead.api.application.port.in.CreateEmergencyReservationCommand;
import com.medhead.api.application.port.in.CreateEmergencyReservationUseCase;
import com.medhead.api.application.port.in.EmergencyReservationResult;
import com.medhead.api.application.service.CreateEmergencyReservationService;

/** Adds a PostgreSQL transaction boundary around the framework-free reservation use case. */
final class TransactionalEmergencyReservationUseCase implements CreateEmergencyReservationUseCase {

    private final CreateEmergencyReservationService delegate;
    private final TransactionTemplate transactionTemplate;

    TransactionalEmergencyReservationUseCase(
            CreateEmergencyReservationService delegate, TransactionTemplate transactionTemplate) {
        this.delegate = delegate;
        this.transactionTemplate = transactionTemplate;
    }

    /** Runs inventory, idempotency, reservation, and outbox writes in one transaction. */
    @Override
    public EmergencyReservationResult create(
            String principal, String idempotencyKey, CreateEmergencyReservationCommand command) {
        return transactionTemplate.execute(status -> delegate.create(principal, idempotencyKey, command));
    }
}
