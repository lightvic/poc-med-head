package com.medhead.api.domain.model;

/** A supported NHS specialty and its source reference code. */
public enum Specialty {
    CARDIOLOGY("Cardiology", "320", "NHS Main Specialty"),
    CLINICAL_IMMUNOLOGY("Clinical Immunology", "313", "NHS Main Specialty"),
    DIAGNOSTIC_NEUROPATHOLOGY("Diagnostic Neuropathology", "086", "NHS Occupation");

    private final String displayName;
    private final String referenceCode;
    private final String referenceSet;

    Specialty(String displayName, String referenceCode, String referenceSet) {
        this.displayName = displayName;
        this.referenceCode = referenceCode;
        this.referenceSet = referenceSet;
    }

    /** Returns the NHS display name for this specialty. */
    public String displayName() {
        return displayName;
    }

    /** Returns the code in its source NHS reference set. */
    public String referenceCode() {
        return referenceCode;
    }

    /** Returns the NHS reference set that defines this code. */
    public String referenceSet() {
        return referenceSet;
    }
}
