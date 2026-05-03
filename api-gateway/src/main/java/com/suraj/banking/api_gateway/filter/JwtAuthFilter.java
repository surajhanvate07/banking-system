package com.suraj.banking.api_gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Component
public class JwtAuthFilter extends AbstractGatewayFilterFactory<JwtAuthFilter.Config> {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";
    private final WebClient webClient;
//    @Value("${auth.service.url}")
//    private String AUTH_VALIDATE_URL;

    public JwtAuthFilter(WebClient webClient) {
        super(Config.class);
        this.webClient = webClient;
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            // 1. Extract Authorization header
            String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

            if (authHeader == null || authHeader.isBlank() || !authHeader.startsWith(BEARER_PREFIX)) {
                log.warn("Missing or malformed Authorization header for path: {}",
                        exchange.getRequest().getPath());
                exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                return exchange.getResponse().setComplete();
            }

            String token = authHeader.substring(BEARER_PREFIX.length());

            // 2. Call auth-service /api/auth/validate to verify the token
            return webClient.get()
                    .uri("http://auth-service/api/auth/validate?token=" + token)
                    .exchangeToMono(response -> {
                        log.info("Auth service response status: {}", response.statusCode());
                        if (response.statusCode().is2xxSuccessful()) {
                            return response.toBodilessEntity();
                        } else {
                            log.warn("Auth service returned non-2xx: {}", response.statusCode());
                            return Mono.error(new RuntimeException("Invalid token, status: " + response.statusCode()));
                        }
                    })
                    .flatMap(response -> {
                        log.info("Token valid, forwarding request to downstream");
                        // 3a. Token valid — forward the request downstream
                        // Pass username in header so downstream services can use it
                        var mutatedRequest = exchange.getRequest()
                                .mutate()
                                .header("X-Auth-Token", token)
                                .build();
                        return chain.filter(exchange.mutate().request(mutatedRequest).build());
                    })
                    .onErrorResume(error -> {
                        // 3b. Token invalid or auth-service unreachable
                        log.error("Token validation failed: {}", error.getMessage());
                        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                        return exchange.getResponse().setComplete();
                    });
        };
    }

    // Config class required by AbstractGatewayFilterFactory (even if empty)
    public static class Config {
        // Add configurable properties here if needed in the future
        // e.g. skip paths, required roles, etc.
    }
}
