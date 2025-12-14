package com.shadowledger.gateway.config;

import java.util.List;
import java.util.stream.Collectors;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.server.BearerTokenServerAuthenticationEntryPoint;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.http.HttpStatus;

import reactor.core.publisher.Mono;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

        @Bean
        public SecurityWebFilterChain filterChain(ServerHttpSecurity http, ReactiveJwtDecoder jwtDecoder) {
                return http
                                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)

                                // Explicitly handle exceptions to prevent Basic Auth fallback
                                .exceptionHandling(exceptions -> exceptions
                                                .authenticationEntryPoint(
                                                                new BearerTokenServerAuthenticationEntryPoint())
                                                .accessDeniedHandler((exchange,
                                                                denied) -> Mono.fromRunnable(() -> exchange
                                                                                .getResponse()
                                                                                .setStatusCode(HttpStatus.FORBIDDEN))))

                                .authorizeExchange(exchanges -> exchanges
                                                .pathMatchers("/actuator/**").permitAll()
                                                .pathMatchers("/auth/**").permitAll()
                                                .pathMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html",
                                                                "/webjars/**")
                                                .permitAll()
                                                .pathMatchers("/events/**", "/accounts/**").hasRole("USER")
                                                .pathMatchers("/drift-check/**").hasRole("AUDITOR")
                                                .pathMatchers("/correct/**").hasRole("ADMIN")
                                                .anyExchange().authenticated())

                                .oauth2ResourceServer(oauth2 -> oauth2
                                                .jwt(jwt -> jwt
                                                                .jwtAuthenticationConverter(
                                                                                this::jwtAuthenticationConverter)
                                                                .jwtDecoder(jwtDecoder)))

                                .build();
        }

        @Bean
        public ReactiveJwtDecoder jwtDecoder(SecretKey secretKey) {
                // Wrap the key in SecretKeySpec to ensure Nimbus treats it as a RAW key for
                // HMAC
                SecretKeySpec secretKeySpec = new SecretKeySpec(secretKey.getEncoded(), "HmacSHA256");

                return NimbusReactiveJwtDecoder.withSecretKey(secretKeySpec)
                                .macAlgorithm(MacAlgorithm.HS256)
                                .build();
        }

        private Mono<AbstractAuthenticationToken> jwtAuthenticationConverter(Jwt jwt) {
                List<String> roles = jwt.getClaimAsStringList("roles");

                // Handle case where roles might be null to avoid NPE
                if (roles == null) {
                        roles = List.of();
                }

                var authorities = roles.stream()
                                .map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                                .collect(Collectors.toList());

                return Mono.just(new JwtAuthenticationToken(jwt, authorities));
        }
}
