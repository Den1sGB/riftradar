package com.riftradar.riot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.riftradar.common.ApiException;
import com.riftradar.common.RateLimitService;
import com.riftradar.common.RateLimitService.RateLimitDecision;
import com.riftradar.config.RiftRadarProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

class HttpRiotGatewayTest {

    private static RiftRadarProperties props(String apiKey) {
        return new RiftRadarProperties(
                new RiftRadarProperties.Jwt("12345678901234567890123456789012", "riftradar", 900, 604800),
                new RiftRadarProperties.Cors(List.of()),
                new RiftRadarProperties.RateLimit(true, 30, 60, 40, 50),
                new RiftRadarProperties.Riot("http", apiKey, "BR1", "AMERICAS", 300, 86400, 3000, 5000)
        );
    }

    @Test
    void refusesToStartWithoutARealApiKey() {
        RateLimitService rateLimitService = mock(RateLimitService.class);
        assertThatThrownBy(() -> new HttpRiotGateway(RestClient.builder(), props(""), rateLimitService))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new HttpRiotGateway(RestClient.builder(), props("RGAPI-replace-with-your-key"), rateLimitService))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void stopsCallingRiotOnceTheGlobalOutboundBudgetIsExhausted() {
        RateLimitService rateLimitService = mock(RateLimitService.class);
        when(rateLimitService.check(eq(HttpRiotGateway.OUTBOUND_BUCKET), eq(50)))
                .thenReturn(new RateLimitDecision(false, 0, 30));
        HttpRiotGateway gateway = new HttpRiotGateway(RestClient.builder(), props("RGAPI-test-key"), rateLimitService);

        // No HTTP call is attempted: the guard rejects before the request is built.
        assertThatThrownBy(() -> gateway.findMatchById(RiotRegion.fromPlatform("BR1"), "BR1_123"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(api.getErrorCode()).isEqualTo("riot_budget_exhausted");
                });
    }

    @Test
    void whitespaceAroundAPastedKeyIsIgnored() {
        RateLimitService rateLimitService = mock(RateLimitService.class);
        assertThatThrownBy(() -> new HttpRiotGateway(RestClient.builder(), props("   \n"), rateLimitService))
                .isInstanceOf(IllegalStateException.class);
        // A real key surrounded by whitespace is accepted (and stripped before use).
        new HttpRiotGateway(RestClient.builder(), props("  RGAPI-test-key\n"), rateLimitService);
    }
}
