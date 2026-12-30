package com.medhead.api.adapter.in.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

class OpenApiContractControllerTest {

    @Test
    void returnsTheCanonicalYamlContract() throws IOException {
        ResponseEntity<Resource> response = new OpenApiContractController().getContract();

        assertEquals(MediaType.valueOf("application/yaml"), response.getHeaders().getContentType());
        assertNotNull(response.getBody());
        String contract = new String(response.getBody().getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(contract.contains("openapi: 3.1.0"));
        assertTrue(contract.contains("Fred Brooks"));
    }
}
