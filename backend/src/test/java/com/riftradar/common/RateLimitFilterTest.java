package com.riftradar.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.riftradar.common.RateLimitService.RateLimitDecision;
import com.riftradar.config.RiftRadarProperties;
import jakarta.servlet.FilterChain;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@ExtendWith(MockitoExtension.class)
class RateLimitFilterTest {

    @Mock
    private RateLimitService rateLimitService;
    @Mock
    private FilterChain chain;

    private RateLimitFilter filter;

    @BeforeEach
    void setUp() {
        RiftRadarProperties props = new RiftRadarProperties(
                new RiftRadarProperties.Jwt("12345678901234567890123456789012", "riftradar", 900, 604800),
                new RiftRadarProperties.Cors(List.of()),
                new RiftRadarProperties.RateLimit(true, 30, 60, 40, 50),
                new RiftRadarProperties.Riot("mock", "", "BR1", "AMERICAS", 300, 86400, 3000, 5000)
        );
        filter = new RateLimitFilter(rateLimitService, props);
    }

    @Test
    void spoofedForwardedForHeaderDoesNotChangeTheRateLimitBucket() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setRemoteAddr("203.0.113.7");
        request.addHeader("X-Forwarded-For", "1.2.3.4");
        when(rateLimitService.check(eq("auth:203.0.113.7"), anyInt())).thenReturn(new RateLimitDecision(true, 10, 0));

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        verify(rateLimitService).check(eq("auth:203.0.113.7"), anyInt());
        verify(chain).doFilter(eq(request), any());
    }

    @Test
    void blockedRequestGets429WithRetryAfterAndNeverReachesTheController() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/summoners/BR1/Faker/KR1");
        request.setRemoteAddr("198.51.100.9");
        when(rateLimitService.check(eq("riot:198.51.100.9"), eq(40))).thenReturn(new RateLimitDecision(false, 0, 42));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isEqualTo("42");
        assertThat(response.getContentAsString()).contains("rate_limit_exceeded");
        verify(chain, never()).doFilter(any(), any());
    }
}
