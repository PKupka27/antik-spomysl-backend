package cz.antik.newsletter.configuration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;
import cz.antik.newsletter.repository.pofil.PFLUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Reads the {@code pofil_auth} httpOnly cookie, validates the pofil-user JWT, checks
 * {@code tokenVersion}, and sets {@code ROLE_POFIL_USER} authentication if everything is valid.
 *
 * <p>Runs <em>after</em> {@link AuthTokenFilter} — admin Bearer auth always wins.
 * Sets authentication only when no prior authentication is established for this request.
 *
 * <p>Email lookup is case-insensitive with trim normalisation to handle legacy mixed-case data.
 */
@Component
@RequiredArgsConstructor
public class PFLUserCookieFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(PFLUserCookieFilter.class);

    private final JwtUtils jwtUtils;
    private final AppPofilAuthProperties authProps;
    private final PFLUserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        // Don't override admin Bearer auth
        if (SecurityContextHolder.getContext().getAuthentication() == null
            || !SecurityContextHolder.getContext().getAuthentication().isAuthenticated()) {

            String token = extractCookie(request);
            if (token != null) {
                try {
                    if (jwtUtils.validatePflUserToken(token)) {
                        String email = jwtUtils.getEmailFromPflUserToken(token);
                        if (email != null) {
                            String normalized = email.trim().toLowerCase();
                            userRepository.findByEmailIgnoreCase(normalized).ifPresent(user -> {
                                // Validate tokenVersion — invalidated on logout / password-reset
                                Long jwtVersion = jwtUtils.getPflUserTokenVersion(token);
                                long cookieTv = jwtVersion != null ? jwtVersion : 0L;
                                long dbTv = user.getTokenVersion() != null ? user.getTokenVersion() : 0L;
                                if (cookieTv != dbTv) {
                                    log.debug("PFLUserCookieFilter: tokenVersion mismatch for user {} ({} vs {})",
                                        user.getId(), cookieTv, dbTv);
                                    return; // token was invalidated
                                }
                                var auth = new UsernamePasswordAuthenticationToken(
                                    normalized, null,
                                    List.of(new SimpleGrantedAuthority("ROLE_POFIL_USER"))
                                );
                                SecurityContextHolder.getContext().setAuthentication(auth);
                            });
                        }
                    }
                } catch (Exception e) {
                    log.debug("Invalid pofil_auth cookie: {}", e.getMessage());
                }
            }
        }
        chain.doFilter(request, response);
    }

    private String extractCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        String name = authProps.cookieName();
        for (Cookie c : cookies) {
            if (name.equals(c.getName())) return c.getValue();
        }
        return null;
    }
}
