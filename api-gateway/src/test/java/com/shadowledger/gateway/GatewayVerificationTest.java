package com.shadowledger.gateway;

import com.github.tomakehurst.wiremock.client.WireMock;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@SpringBootTest(webEnvironment = RANDOM_PORT, properties = { "spring.main.allow-bean-definition-overriding=true" })
@AutoConfigureWireMock(port = 0)
@ActiveProfiles("test")
@AutoConfigureWebTestClient
public class GatewayVerificationTest {

        @Autowired
        private WebTestClient webTestClient;

        @Value("${JWT_SECRET}")
        private String jwtSecret;

        @BeforeEach
        public void setup() {
                WireMock.reset();

                // Stub backend services
                stubFor(post(urlMatching("/events.*"))
                                .willReturn(aResponse().withStatus(200).withBody("Event Processed")));

                stubFor(get(urlMatching("/accounts/.*"))
                                .willReturn(aResponse().withStatus(200).withBody("Balance")));

                stubFor(post(urlMatching("/drift-check.*"))
                                .willReturn(aResponse().withStatus(200).withBody("Drift Checked")));

                stubFor(post(urlMatching("/correct/.*"))
                                .willReturn(aResponse().withStatus(200).withBody("Corrected")));
        }

        private String generateToken(String username, String role) {
                SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
                return Jwts.builder()
                                .setSubject(username)
                                .claim("roles", List.of(role))
                                .setIssuedAt(new Date())
                                .setExpiration(new Date(System.currentTimeMillis() + 3600000))
                                .signWith(key, io.jsonwebtoken.SignatureAlgorithm.HS256)
                                .compact();
        }

        // ------------------------------------------------------------------------------------------------
        // 1. Authentication Tests
        // ------------------------------------------------------------------------------------------------

        @Test
        void healthCheck_ShouldBePublic() {
                webTestClient.get().uri("/actuator/health")
                                .exchange()
                                .expectStatus().isOk();
        }

        @Test
        void protectedEndpoint_NoToken_ShouldReturn401() {
                webTestClient.post().uri("/events")
                                .exchange()
                                .expectStatus().isUnauthorized();
        }

        @Test
        void protectedEndpoint_MalformedToken_ShouldReturn401() {
                webTestClient.post().uri("/events")
                                .header("Authorization", "Bearer invalid-token-string")
                                .exchange()
                                .expectStatus().isUnauthorized();
        }

        // ------------------------------------------------------------------------------------------------
        // 2. RBAC Tests
        // ------------------------------------------------------------------------------------------------

        @Test
        void userRole_CanAccessEvents() {
                String token = generateToken("user1", "USER");

                webTestClient.post().uri("/events")
                                .header("Authorization", "Bearer " + token)
                                .exchange()
                                .expectStatus().isOk()
                                .expectBody(String.class).isEqualTo("Event Processed");

                verify(postRequestedFor(urlMatching("/events.*")));
        }

        @Test
        void userRole_CannotAccessDriftCheck() {
                String token = generateToken("user1", "USER");

                webTestClient.post().uri("/drift-check")
                                .header("Authorization", "Bearer " + token)
                                .exchange()
                                .expectStatus().isForbidden();
        }

        @Test
        void auditorRole_CanAccessDriftCheck() {
                String token = generateToken("auditor1", "AUDITOR");

                webTestClient.post().uri("/drift-check")
                                .header("Authorization", "Bearer " + token)
                                .exchange()
                                .expectStatus().isOk();
        }

        @Test
        void auditorRole_CannotAccessEvents() {
                String token = generateToken("auditor1", "AUDITOR");

                webTestClient.post().uri("/events")
                                .header("Authorization", "Bearer " + token)
                                .exchange()
                                .expectStatus().isForbidden();
        }

        @Test
        void adminRole_CanAccessCorrection() {
                String token = generateToken("admin1", "ADMIN");

                webTestClient.post().uri("/correct/123")
                                .header("Authorization", "Bearer " + token)
                                .exchange()
                                .expectStatus().isOk();
        }

        // ------------------------------------------------------------------------------------------------
        // 3. Routing & Body Preservation
        // ------------------------------------------------------------------------------------------------

        @Test
        void routing_ShouldPreserveBodyAndMethod() {
                String token = generateToken("user1", "USER");
                String body = "{\"data\":\"test\"}";

                webTestClient.post().uri("/events")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .bodyValue(body)
                                .exchange()
                                .expectStatus().isOk();

                verify(postRequestedFor(urlMatching("/events"))
                                .withRequestBody(equalTo(body)));
        }

        // ------------------------------------------------------------------------------------------------
        // 4. Traceability
        // ------------------------------------------------------------------------------------------------

        @Test
        void traceId_ShouldBeGeneratedAndPropagated() {
                String token = generateToken("user1", "USER");

                webTestClient.post().uri("/events")
                                .header("Authorization", "Bearer " + token)
                                .exchange()
                                .expectStatus().isOk()
                                .expectHeader().valueMatches("X-Trace-Id", ".+"); // Should be present in response

                // Verify propagation to backend
                verify(postRequestedFor(urlMatching("/events"))
                                .withHeader("X-Trace-Id", matching(".+")));
        }

        @Test
        void traceId_ShouldBePreservedIfPresent() {
                String token = generateToken("user1", "USER");
                String existingTraceId = "custom-trace-id-123";

                webTestClient.post().uri("/events")
                                .header("Authorization", "Bearer " + token)
                                .header("X-Trace-Id", existingTraceId)
                                .exchange()
                                .expectStatus().isOk()
                                .expectHeader().valueEquals("X-Trace-Id", existingTraceId);

                // Verify propagation to backend
                verify(postRequestedFor(urlMatching("/events"))
                                .withHeader("X-Trace-Id", equalTo(existingTraceId)));
        }
}
