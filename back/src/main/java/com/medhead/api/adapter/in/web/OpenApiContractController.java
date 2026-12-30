package com.medhead.api.adapter.in.web;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Serves the canonical OpenAPI contract for the local Swagger UI only. */
@RestController
@Profile("local")
public class OpenApiContractController {

    private final Resource contract = new ClassPathResource("api-contract/openapi.yaml");

    /** Returns the repository OpenAPI YAML as a local-only resource. */
    @GetMapping(value = "/openapi.yaml", produces = "application/yaml")
    public ResponseEntity<Resource> getContract() {
        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("application/yaml"))
                .body(contract);
    }
}
