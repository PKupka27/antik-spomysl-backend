package cz.antik.newsletter.controller.pofil;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;

import java.time.Duration;

/**
 * Cache-Control pro veřejné pofil GETy (CloudFront edge cache přes {@code s-maxage}).
 * Admin ({@code Authorization}) a přihlášený zákazník ({@code pofil_auth} cookie) → nikdy necachovat.
 *
 * <p>Spring Security svou výchozí {@code no-cache, no-store} hlavičku nepřepíše, když ji controller nastaví sám.
 */
final class PFLCacheHeaders {

    /** Musí odpovídat {@code pofil.auth.cookie-name} (AppPofilAuthProperties, výchozí i v application.yml). */
    static final String AUTH_COOKIE = "pofil_auth";

    static final Duration CATEGORY_BROWSER = Duration.ofMinutes(5);
    static final Duration CATEGORY_CDN = Duration.ofHours(1);
    static final Duration CONFIG_BROWSER = Duration.ofMinutes(5);
    static final Duration CONFIG_CDN = Duration.ofMinutes(10);

    private PFLCacheHeaders() {}

    static CacheControl publicCache(HttpServletRequest req, Duration browser, Duration cdn) {
        if (req.getHeader("Authorization") != null || hasAuthCookie(req)) {
            return CacheControl.noStore();
        }
        return CacheControl.maxAge(browser).sMaxAge(cdn).cachePublic();
    }

    private static boolean hasAuthCookie(HttpServletRequest req) {
        Cookie[] cookies = req.getCookies();
        if (cookies == null) return false;
        for (Cookie c : cookies) {
            if (AUTH_COOKIE.equals(c.getName())) return true;
        }
        return false;
    }
}
