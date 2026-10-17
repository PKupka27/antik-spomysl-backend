package cz.antik.newsletter.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PFLOrderRateLimitFilterTest {

    private static MockHttpServletRequest order(String remote, String xff) {
        MockHttpServletRequest r = new MockHttpServletRequest("POST", "/pofil/orders");
        r.setRemoteAddr(remote);
        if (xff != null) r.addHeader("X-Forwarded-For", xff);
        return r;
    }

    private static int status(PFLOrderRateLimitFilter f, MockHttpServletRequest r) throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        f.doFilter(r, res, new MockFilterChain());
        return res.getStatus();
    }

    @Test
    void spoofedXffIgnoredWithoutTrustedProxy() throws Exception {
        PFLOrderRateLimitFilter f = new PFLOrderRateLimitFilter(List.of());
        for (int i = 0; i < PFLOrderRateLimitFilter.MAX_REQUESTS; i++) {
            assertEquals(200, status(f, order("1.2.3.4", "10.0.0." + i)));
        }
        assertEquals(429, status(f, order("1.2.3.4", "10.0.0.99")));
        assertEquals(200, status(f, order("5.6.7.8", null)));
    }

    @Test
    void resolveClientIp_usesRemoteAddrByDefault() {
        PFLOrderRateLimitFilter f = new PFLOrderRateLimitFilter(List.of());
        assertEquals("1.2.3.4", f.resolveClientIp(order("1.2.3.4", "9.9.9.9")));
    }

    @Test
    void resolveClientIp_trustedProxyUsesRightmostUntrustedEntry() {
        PFLOrderRateLimitFilter f = new PFLOrderRateLimitFilter(List.of("127.0.0.1", "10.0.0.2"));
        assertEquals("8.8.8.8", f.resolveClientIp(order("127.0.0.1", "6.6.6.6, 8.8.8.8, 10.0.0.2")));
        assertEquals("127.0.0.1", f.resolveClientIp(order("127.0.0.1", null)));
        assertEquals("3.3.3.3", f.resolveClientIp(order("3.3.3.3", "8.8.8.8")));
    }

    @Test
    void onlyOrderCreationIsCounted() throws Exception {
        PFLOrderRateLimitFilter f = new PFLOrderRateLimitFilter(List.of());
        assertTrue(f.isOrderAttempt(order("1.1.1.1", null)));
        assertTrue(f.isOrderAttempt(new MockHttpServletRequest("POST", "/pofil/orders/")));
        assertFalse(f.isOrderAttempt(new MockHttpServletRequest("GET", "/pofil/orders")));
        assertFalse(f.isOrderAttempt(new MockHttpServletRequest("POST", "/pofil/orders/1/send-email")));
        assertFalse(f.isOrderAttempt(new MockHttpServletRequest("OPTIONS", "/pofil/orders")));
        for (int i = 0; i < 20; i++) {
            MockHttpServletRequest get = new MockHttpServletRequest("GET", "/pofil/orders/1");
            get.setRemoteAddr("1.1.1.1");
            assertEquals(200, status(f, get));
        }
        assertEquals(200, status(f, order("1.1.1.1", null)));
    }
}
