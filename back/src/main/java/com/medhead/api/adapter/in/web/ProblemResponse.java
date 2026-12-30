package com.medhead.api.adapter.in.web;

/** RFC 9457 problem response with a stable MedHead error code. */
public record ProblemResponse(String type, String title, int status, String detail, String code) {
}
