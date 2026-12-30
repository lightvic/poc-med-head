package com.medhead.api.adapter.config;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;

import tools.jackson.databind.ObjectMapper;
import com.medhead.api.adapter.in.web.ProblemResponse;

/** Protects emergency reservation requests with JWT resource-server authentication. */
@Configuration
public class SecurityConfiguration {

    /** Creates the HTTP security filter chain for the API and local Swagger endpoints. */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AuthenticationEntryPoint problemEntryPoint)
            throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.POST, "/api/v1/emergency-requests").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(problemEntryPoint))
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .authenticationEntryPoint(problemEntryPoint)
                        .jwt(Customizer.withDefaults()))
                .build();
    }

    /**
     * Creates a decoder that verifies signed JWTs using the configured JWK Set and issuer.
     * With either setting absent, the decoder rejects every token so the API remains fail-closed.
     */
    @Bean
    JwtDecoder jwtDecoder(
            @Value("${medhead.security.jwt.jwk-set-uri:}") String jwkSetUri,
            @Value("${medhead.security.jwt.issuer-uri:}") String issuerUri) {
        if (jwkSetUri.isBlank() || issuerUri.isBlank()) {
            return token -> {
                throw new BadJwtException("JWT issuer and JWK Set URI are not configured");
            };
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        OAuth2TokenValidator<Jwt> subjectValidator = token -> {
            if (token.getSubject() == null || token.getSubject().isBlank()) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "JWT subject is required", null));
            }
            return OAuth2TokenValidatorResult.success();
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuerUri), subjectValidator));
        return decoder;
    }

    /** Writes the contract-shaped authentication failure without logging token contents. */
    @Bean
    AuthenticationEntryPoint problemAuthenticationEntryPoint(ObjectMapper objectMapper) {
        return (request, response, exception) -> writeUnauthorized(objectMapper, response);
    }

    private static void writeUnauthorized(ObjectMapper objectMapper,
            jakarta.servlet.http.HttpServletResponse response) throws IOException {
        response.setStatus(401);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader("WWW-Authenticate", "Bearer");
        objectMapper.writeValue(response.getOutputStream(), new ProblemResponse(
                "about:blank", "Authentification requise", 401,
                "Un jeton Bearer JWT valide est requis.", "UNAUTHENTICATED"));
    }
}
