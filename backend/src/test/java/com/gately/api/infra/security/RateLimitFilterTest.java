package com.gately.api.infra.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gately.api.config.RateLimitProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void shouldBlockRequestsExceedingAuthLimitAndReturn429WithRetryAfter() throws Exception {
        RateLimitProperties props = new RateLimitProperties(true, false, 2, 60, 10, 60, 100);
        RateLimitFilter filter = new RateLimitFilter(props, objectMapper);

        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/login");
            req.setRemoteAddr("198.51.100.10");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }

        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/auth/login");
        blockedReq.setRemoteAddr("198.51.100.10");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, new MockFilterChain());

        assertThat(blockedRes.getStatus()).isEqualTo(429);
        assertThat(blockedRes.getHeader("Retry-After")).isNotBlank();
        assertThat(blockedRes.getContentAsString()).contains("Muitas requisições");
    }

    @Test
    void shouldIgnoreForwardedForHeaderWhenProxyTrustIsDisabled() throws Exception {
        RateLimitProperties props = new RateLimitProperties(true, false, 1, 60, 10, 60, 100);
        RateLimitFilter filter = new RateLimitFilter(props, objectMapper);

        MockHttpServletRequest first = new MockHttpServletRequest("POST", "/api/auth/login");
        first.setRemoteAddr("203.0.113.5");
        first.addHeader("X-Forwarded-For", "1.1.1.1");
        MockHttpServletResponse firstRes = new MockHttpServletResponse();
        filter.doFilter(first, firstRes, new MockFilterChain());
        assertThat(firstRes.getStatus()).isEqualTo(200);

        MockHttpServletRequest spoofed = new MockHttpServletRequest("POST", "/api/auth/login");
        spoofed.setRemoteAddr("203.0.113.5");
        spoofed.addHeader("X-Forwarded-For", "2.2.2.2");
        MockHttpServletResponse spoofedRes = new MockHttpServletResponse();
        filter.doFilter(spoofed, spoofedRes, new MockFilterChain());
        assertThat(spoofedRes.getStatus()).isEqualTo(429);
    }

    @Test
    void shouldRespectForwardedForHeaderWhenProxyTrustIsEnabled() throws Exception {
        RateLimitProperties props = new RateLimitProperties(true, true, 1, 60, 10, 60, 100);
        RateLimitFilter filter = new RateLimitFilter(props, objectMapper);

        MockHttpServletRequest clientA = new MockHttpServletRequest("POST", "/api/auth/login");
        clientA.setRemoteAddr("10.0.0.1");
        clientA.addHeader("X-Forwarded-For", "198.51.100.1, 10.0.0.1");
        MockHttpServletResponse resA = new MockHttpServletResponse();
        filter.doFilter(clientA, resA, new MockFilterChain());
        assertThat(resA.getStatus()).isEqualTo(200);

        MockHttpServletRequest clientB = new MockHttpServletRequest("POST", "/api/auth/login");
        clientB.setRemoteAddr("10.0.0.1");
        clientB.addHeader("X-Forwarded-For", "198.51.100.2, 10.0.0.1");
        MockHttpServletResponse resB = new MockHttpServletResponse();
        filter.doFilter(clientB, resB, new MockFilterChain());
        assertThat(resB.getStatus()).isEqualTo(200);
    }
}
