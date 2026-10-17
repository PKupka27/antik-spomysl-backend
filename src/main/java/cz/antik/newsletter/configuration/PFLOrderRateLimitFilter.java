package cz.antik.newsletter.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Simple in-memory rate limiter for order creation (POST /pofil/orders).
 * Allows at most 10 order attempts per minute per client IP.
 * Runs before the security filter chain (@Order(1)).
 *
 * <h2>Client IP resolution</h2>
 * Production runs on AWS Elastic Beanstalk (ALB -> nginx -> app). application.yml sets
 * {@code server.forward-headers-strategy=native}, so Tomcat's RemoteIpValve rewrites
 * {@link HttpServletRequest#getRemoteAddr()} to the real client IP: it walks X-Forwarded-For from the
 * right and skips hops matching Spring Boot's default {@code server.tomcat.remoteip.internal-proxies}
 * (10/8, 172.16/12, 192.168/16, 127/8, 169.254/16, 100.64/10, ::1, fc00::/7 ...), which covers nginx on
 * localhost and the ALB's private VPC addresses. A client-spoofed leftmost XFF value is thus ignored.
 * This filter therefore keys on {@code getRemoteAddr()} by default.
 * <ul>
 *   <li>With forward-headers handling enabled (current setup) nothing else is needed.</li>
 *   <li>Fallback (only if forward-headers handling is disabled): list reverse-proxy IPs in {@code pofil.rate-limit.trusted-proxies}
 *       (comma separated). Only when the direct peer is one of them is XFF consulted, and then the
 *       <b>rightmost</b> entry that is not itself a trusted proxy is used (the one appended by our
 *       proxy), never the client-controlled leftmost one.</li>
 * </ul>
 */
@Component
@Order(1)
public class PFLOrderRateLimitFilter extends OncePerRequestFilter {

    static final int MAX_REQUESTS = 10;
    private static final long WINDOW_MS = 60_000L;
    private static final String ORDERS_PATH = "/pofil/orders";

    private final ConcurrentHashMap<String, Deque<Long>> windowMap = new ConcurrentHashMap<>();
    private final Set<String> trustedProxies;

    public PFLOrderRateLimitFilter(@Value("${pofil.rate-limit.trusted-proxies:}") List<String> trustedProxies) {
        this.trustedProxies = trustedProxies == null ? Set.of() : trustedProxies.stream()
            .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (isOrderAttempt(request)) {
            String ip = resolveClientIp(request);
            long now = System.currentTimeMillis();

            Deque<Long> timestamps = windowMap.computeIfAbsent(ip, k -> new ArrayDeque<>());
            synchronized (timestamps) {
                while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_MS) {
                    timestamps.pollFirst();
                }
                if (timestamps.size() >= MAX_REQUESTS) {
                    response.setStatus(429);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"error\":\"TOO_MANY_REQUESTS\",\"message\":\"Příliš mnoho požadavků. Zkuste to za chvíli.\"}");
                    return;
                }
                timestamps.addLast(now);
            }
            evictStale(now);
        }
        chain.doFilter(request, response);
    }

    /** Only the create-order endpoint counts (POST /pofil/orders, optional trailing slash, without context path). */
    boolean isOrderAttempt(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) return false;
        String path = request.getRequestURI();
        String ctx = request.getContextPath();
        if (path == null) return false;
        if (ctx != null && !ctx.isEmpty() && path.startsWith(ctx)) path = path.substring(ctx.length());
        if (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        return ORDERS_PATH.equals(path);
    }

    String resolveClientIp(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        if (trustedProxies.isEmpty() || !trustedProxies.contains(remote)) {
            return remote;
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (xff == null || xff.isBlank()) return remote;
        String[] parts = xff.split(",");
        for (int i = parts.length - 1; i >= 0; i--) {
            String candidate = parts[i].trim();
            if (!candidate.isEmpty() && !trustedProxies.contains(candidate)) return candidate;
        }
        return remote;
    }

    /** Prevent unbounded growth of the map by dropping IPs with no request in the current window. */
    private void evictStale(long now) {
        if (windowMap.size() < 1000) return;
        windowMap.entrySet().removeIf(e -> {
            Deque<Long> d = e.getValue();
            synchronized (d) {
                return d.isEmpty() || now - d.peekLast() > WINDOW_MS;
            }
        });
    }
}
