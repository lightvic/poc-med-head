package com.medhead.api.application.port.in;

/** Indicates that no hospital can currently accept the requested specialty. */
public final class NoEligibleHospitalException extends RuntimeException {

    /** Creates the no-eligible-hospital outcome. */
    public NoEligibleHospitalException() {
        super("No hospital has the requested specialty and an available bed");
    }
}
