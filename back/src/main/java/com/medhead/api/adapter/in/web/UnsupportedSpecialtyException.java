package com.medhead.api.adapter.in.web;

/** Indicates a syntactically valid specialty that is not in the NHS-backed API subset. */
public final class UnsupportedSpecialtyException extends RuntimeException {

    /** Creates the unsupported-specialty outcome. */
    public UnsupportedSpecialtyException() {
        super("La spécialité n'est pas prise en charge.");
    }
}
