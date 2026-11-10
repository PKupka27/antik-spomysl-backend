package cz.antik.newsletter.configuration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PFLAuthRateLimitFilter}.
 *
 * Tests verify that:
 * <ul>
 *   <li>5 login attempts from one IP are allowed within the window</li>
 *   <li>the 6th attempt returns HTTP 429</li>
 *   <li>a trusted proxy passes the client IP via X-Forwarded-For (leftmost value)</li>
 * </ul>
 */
class PFLAuthRateLimitFilterTest {

    private static final String LOGIN_PATH = "/pofil/auth/login";
    private static final String PROXY_IP   = "10.0.0.1";
    private static final String CLIENT_IP  = "203.0.113.42";

    // Filter with no trusted proxies — direct connection
    private PFLAuthRateLimitFilter filterDirect;
    // Filter that trusts PROXY_IP
    private PFLAuthRateLimitFilter filterBehindProxy;

    @BeforeEach
    void setUp() {
        filterDirect      = new PFLAuthRateLimitFilter(List.of());
        filterBehindProxy = new PFLAuthRateLimitFilter(List.of(PROXY_IP));
    }

    // ─── direct connection ────────────────────────────────────────────────────

    @Test
    void fiveLoginAttempts_areAllowed() throws Exception {
        for (int i = 1; i <= 5; i++) {
            MockHttpServletResponse resp = doPost(filterDirect, LOGIN_PATH, CLIENT_IP, null);
            assertThat(resp.getStatus())
                .as("attempt %d should be allowed", i)
                .isNotEqualTo(429);
        }
    }

    @Test
    void sixthLoginAttempt_returns429() throws Exception {
        for (int i = 0; i < 5; i++) {
            doPost(filterDirect, LOGIN_PATH, CLIENT_IP, null);
        }
        MockHttpServletResponse sixth = doPost(filterDirect, LOGIN_PATH, CLIENT_IP, null);
        assertThat(sixth.getStatus()).isEqualTo(429);
    }

    @Test
    void sixthLoginAttempt_bodyContainsTooManyRequests() throws Exception {
        for (int i = 0; i < 5; i++) {
            doPost(filterDirect, LOGIN_PATH, CLIENT_IP, null);
        }
        MockHttpServletResponse sixth = doPost(filterDirect, LOGIN_PATH, CLIENT_IP, null);
        assertThat(sixth.getContentAsString()).contains("TOO_MANY_REQUESTS");
    }

    @Test
    void differentIps_doNotShareBucket() throws Exception {
        for (int i = 0; i < 5; i++) {
            doPost(filterDirect, LOGIN_PATH, CLIENT_IP, null);
        }
        // A different IP should still be allowed
        MockHttpServletResponse resp = doPost(filterDirect, LOGIN_PATH, "203.0.113.99", null);
        assertThat(resp.getStatus()).isNotEqualTo(429);
    }

    @Test
    void nonLoginPath_isNotRateLimited() throws Exception {
        for (int i = 0; i < 10; i++) {
            MockHttpServletResponse resp = doPost(filterDirect, "/pofil/auth/me", CLIENT_IP, null);
            assertThat(resp.getStatus()).isNotEqualTo(429);
        }
    }

    // ─── behind trusted proxy ─────────────────────────────────────────────────

    @Test
    void behindProxy_xffFirstIpIsUsedForRateLimit() throws Exception {
        // 5 requests from CLIENT_IP via PROXY_IP — XFF: CLIENT_IP, PROXY_IP
        for (int i = 0; i < 5; i++) {
            doPost(filterBehindProxy, LOGIN_PATH, PROXY_IP, CLIENT_IP + ", " + PROXY_IP);
        }
        // 6th — same client IP should be blocked
        MockHttpServletResponse sixth = doPost(filterBehindProxy, LOGIN_PATH, PROXY_IP, CLIENT_IP + ", " + PROXY_IP);
        assertThat(sixth.getStatus()).isEqualTo(429);
    }

    @Test
    void behindProxy_differentClientIp_notBlocked() throws Exception {
        // Exhaust bucket for CLIENT_IP
        for (int i = 0; i < 5; i++) {
            doPost(filterBehindProxy, LOGIN_PATH, PROXY_IP, CLIENT_IP + ", " + PROXY_IP);
        }
        // Different client IP through the same proxy should not be blocked
        MockHttpServletResponse resp = doPost(filterBehindProxy, LOGIN_PATH, PROXY_IP, "203.0.113.99, " + PROXY_IP);
        assertThat(resp.getStatus()).isNotEqualTo(429);
    }

    @Test
    void behindProxy_noXffHeader_fallsBackToRemoteAddr() throws Exception {
        // No XFF — the proxy's own IP is used as the key; exhaust its bucket
        for (int i = 0; i < 5; i++) {
            doPost(filterBehindProxy, LOGIN_PATH, PROXY_IP, null);
        }
        MockHttpServletResponse sixth = doPost(filterBehindProxy, LOGIN_PATH, PROXY_IP, null);
        assertThat(sixth.getStatus()).isEqualTo(429);
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

    private MockHttpServletResponse doPost(PFLAuthRateLimitFilter filter,
                                           String path, String remoteAddr,
                                           String xff) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", path);
        req.setRemoteAddr(remoteAddr);
        if (xff != null) req.addHeader("X-Forwarded-For", xff);

        MockHttpServletResponse resp = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(req, resp, chain);
        return resp;
    }
}
