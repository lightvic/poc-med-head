package com.medhead.api.adapter.in.web;

/** Indicates finite numeric coordinates outside WGS 84 bounds. */
public final class InvalidLocationException extends RuntimeException {

    /** Creates the invalid-location outcome. */
    public InvalidLocationException() {
        super("Latitude ou longitude hors limites.");
    }
}
