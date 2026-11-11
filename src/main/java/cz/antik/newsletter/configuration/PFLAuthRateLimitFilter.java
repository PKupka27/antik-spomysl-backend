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
 * Rate limiter for sensitive auth endpoints (POST /pofil/auth/login and
 * POST /pofil/auth/forgot-password). Runs at @Order(2), after the order rate-limit filter.
 *
 * <ul>
 *   <li>Login: max 5 attempts per minute per IP</li>
 *   <li>Forgot-password: max 3 attempts per 10 minutes per IP</li>
 * </ul>
 *
 * IP resolution follows the same proxy-aware logic as {@link PFLOrderRateLimitFilter}.
 */
@Component
@Order(2)
public class PFLAuthRateLimitFilter extends OncePerRequestFilter {

    private static final long LOGIN_WINDOW_MS         = 60_000L;
    private static final int  LOGIN_MAX               = 5;
    private static final long FORGOT_PASSWORD_WINDOW_MS = 10 * 60_000L;
    private static final int  FORGOT_PASSWORD_MAX     = 3;

    private static final String LOGIN_PATH          = "/pofil/auth/login";
    private static final String REGISTER_PATH       = "/pofil/auth/register";
    private static final String FORGOT_PASS_PATH    = "/pofil/auth/forgot-password";

    private final ConcurrentHashMap<String, Deque<Long>> loginWindow        = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Deque<Long>> forgotPasswordWindow = new ConcurrentHashMap<>();
    private final Set<String> trustedProxies;

    public PFLAuthRateLimitFilter(@Value("${pofil.rate-limit.trusted-proxies:}") List<String> trustedProxies) {
        this.trustedProxies = trustedProxies == null ? Set.of() : trustedProxies.stream()
            .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }

        String path = normalisePath(request);
        boolean isLogin        = LOGIN_PATH.equals(path) || REGISTER_PATH.equals(path);
        boolean isForgotPass   = FORGOT_PASSWORD_WINDOW_MS > 0 && FORGOT_PASS_PATH.equals(path);

        if (!isLogin && !isForgotPass) {
            chain.doFilter(request, response);
            return;
        }

        String ip      = resolveClientIp(request);
        long   now     = System.currentTimeMillis();
        long   window  = isLogin ? LOGIN_WINDOW_MS : FORGOT_PASSWORD_WINDOW_MS;
        int    maxReqs = isLogin ? LOGIN_MAX        : FORGOT_PASSWORD_MAX;
        var    map     = isLogin ? loginWindow      : forgotPasswordWindow;

        Deque<Long> timestamps = map.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > window) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxReqs) {
                response.setStatus(429);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"error\":\"TOO_MANY_REQUESTS\",\"message\":\"Příliš mnoho pokusů. Zkuste to za chvíli.\"}");
                return;
            }
            timestamps.addLast(now);
        }
        chain.doFilter(request, response);
    }

    private String normalisePath(HttpServletRequest request) {
        String path = request.getRequestURI();
        String ctx  = request.getContextPath();
        if (path == null) return "";
        if (ctx != null && !ctx.isEmpty() && path.startsWith(ctx)) path = path.substring(ctx.length());
        if (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        return path;
    }

    /**
     * Resolves the real client IP. When the direct connection comes from a trusted proxy
     * (e.g. CloudFront) the FIRST value in X-Forwarded-For is used: CloudFront places the
     * original client IP as the leftmost entry, so taking index 0 gives the real caller.
     */
    private String resolveClientIp(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        if (trustedProxies.isEmpty() || !trustedProxies.contains(remote)) return remote;
        String xff = request.getHeader("X-Forwarded-For");
        if (xff == null || xff.isBlank()) return remote;
        // X-Forwarded-For: <original-client>, <proxy1>, …  — take the leftmost value
        String first = xff.split(",")[0].trim();
        return first.isEmpty() ? remote : first;
    }
}
