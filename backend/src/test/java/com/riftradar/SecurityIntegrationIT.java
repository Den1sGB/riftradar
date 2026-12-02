package com.riftradar;

import static org.assertj.core.api.Assertions.assertThat;

import com.riftradar.auth.AuthDtos.AuthResponse;
import com.riftradar.auth.AuthDtos.LoginRequest;
import com.riftradar.auth.AuthDtos.RegisterRequest;
import com.riftradar.watchlist.WatchlistDtos.AddWatchlistRequest;
import com.riftradar.watchlist.WatchlistDtos.WatchlistEntryResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * End-to-end checks of the security controls described in docs/threat-model.md,
 * running against real PostgreSQL and Redis containers.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "management.server.port=0",
                // Spring Boot disables metric exporters in tests by default; turn Prometheus on.
                "management.prometheus.metrics.export.enabled=true",
                // Trust no proxy: every X-Forwarded-For header in these tests is a spoof attempt.
                "server.tomcat.remoteip.internal-proxies=192\\\\.0\\\\.2\\\\.1"
        }
)
@AutoConfigureTestRestTemplate
@ActiveProfiles("dev")
class SecurityIntegrationIT {

    @Autowired
    private TestRestTemplate restTemplate;

    @LocalManagementPort
    private int managementPort;

    @Test
    void userCannotDeleteAnotherUsersWatchlistEntry() {
        String aliceToken = register("alice@riftradar.dev", "Alice");
        String bobToken = register("bob@riftradar.dev", "Bob");

        ResponseEntity<WatchlistEntryResponse> added = restTemplate.exchange(
                "/api/v1/watchlist", HttpMethod.POST,
                new HttpEntity<>(new AddWatchlistRequest("BR1", "Faker", "KR1", "rival"), bearer(aliceToken)),
                WatchlistEntryResponse.class);
        assertThat(added.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String entryId = added.getBody().id().toString();

        ResponseEntity<String> bobDelete = restTemplate.exchange(
                "/api/v1/watchlist/" + entryId, HttpMethod.DELETE, new HttpEntity<>(bearer(bobToken)), String.class);
        assertThat(bobDelete.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<WatchlistEntryResponse[]> aliceList = restTemplate.exchange(
                "/api/v1/watchlist", HttpMethod.GET, new HttpEntity<>(bearer(aliceToken)), WatchlistEntryResponse[].class);
        assertThat(aliceList.getBody()).hasSize(1);
    }

    @Test
    void protectedEndpointsRejectMissingOrForgedTokens() {
        ResponseEntity<String> noToken = restTemplate.getForEntity("/api/v1/watchlist", String.class);
        assertThat(noToken.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        String forged = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIwMDAwMDAwMC0wMDAwLTAwMDAtMDAwMC0wMDAwMDAwMDAwMDAiLCJyb2xlIjoiQURNSU4ifQ.invalidsignature";
        ResponseEntity<String> forgedToken = restTemplate.exchange(
                "/api/v1/watchlist", HttpMethod.GET, new HttpEntity<>(bearer(forged)), String.class);
        assertThat(forgedToken.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void metricsAreOnlyReachableOnThePrivateManagementPort() {
        ResponseEntity<String> publicMetrics = restTemplate.getForEntity("/actuator/prometheus", String.class);
        assertThat(publicMetrics.getStatusCode().value()).isIn(401, 403, 404);

        ResponseEntity<String> privateMetrics = restTemplate.getForEntity(
                "http://localhost:" + managementPort + "/actuator/prometheus", String.class);
        assertThat(privateMetrics.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(privateMetrics.getBody()).contains("jvm_memory_used_bytes");

        ResponseEntity<String> readiness = restTemplate.getForEntity("/readyz", String.class);
        assertThat(readiness.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void unknownRoutesReturn404InsteadOf500() {
        ResponseEntity<String> res = restTemplate.getForEntity("/does-not-exist", String.class);
        assertThat(res.getStatusCode().value()).isIn(401, 404);
        ResponseEntity<String> api = restTemplate.getForEntity("/api/v1/meta/nope", String.class);
        assertThat(api.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void spoofingXForwardedForDoesNotBypassLoginRateLimit() {
        HttpStatus lastStatus = null;
        for (int attempt = 0; attempt < 20; attempt++) {
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Forwarded-For", "10.66.0." + attempt);
            lastStatus = HttpStatus.valueOf(restTemplate.exchange(
                    "/api/v1/auth/login", HttpMethod.POST,
                    new HttpEntity<>(new LoginRequest("nobody@riftradar.dev", "wrong-password"), headers),
                    String.class).getStatusCode().value());
            if (lastStatus == HttpStatus.TOO_MANY_REQUESTS) {
                break;
            }
        }
        assertThat(lastStatus).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    private String register(String email, String name) {
        ResponseEntity<AuthResponse> res = restTemplate.postForEntity(
                "/api/v1/auth/register", new RegisterRequest(email, name, "SecurePass123!"), AuthResponse.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return res.getBody().accessToken();
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }
}
