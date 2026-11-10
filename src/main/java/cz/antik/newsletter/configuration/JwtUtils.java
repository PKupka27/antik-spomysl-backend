package cz.antik.newsletter.configuration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Date;

import javax.crypto.SecretKey;

import cz.antik.newsletter.model.common.UserDetailsImpl;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class JwtUtils {
    private static final Logger logger = LoggerFactory.getLogger(JwtUtils.class);

    private final JwtProperties jwtProperties;

    // ─── Admin tokens ─────────────────────────────────────────────────────────

    public String generateJwtToken(UserDetailsImpl userPrincipal) {
        return generateTokenFromUsername(userPrincipal.getUsername());
    }

    public String generateTokenFromUsername(String username) {
        return Jwts.builder()
            .subject(username)
            .issuedAt(new Date())
            .expiration(new Date((new Date()).getTime() + jwtProperties.jwtExpirationMs()))
            .signWith(key())
            .compact();
    }

    public String getUserNameFromJwtToken(String token) {
        return Jwts.parser().verifyWith(key()).build()
            .parseSignedClaims(token).getPayload().getSubject();
    }

    /**
     * Validates an admin Bearer token.
     * <p>Explicitly rejects tokens with {@code type=pofil_user} so that a customer JWT
     * stolen from the cookie cannot be replayed as a Bearer token even when both tokens
     * share the same signing key (the default dev configuration).
     */
    public boolean validateJwtToken(String authToken) {
        try {
            var claims = Jwts.parser().verifyWith(key()).build()
                .parseSignedClaims(authToken).getPayload();
            // Defense-in-depth: customer tokens must never be accepted as admin tokens.
            if ("pofil_user".equals(claims.get("type", String.class))) {
                logger.warn("Rejected pofil_user token presented as admin Bearer token");
                return false;
            }
            return true;
        } catch (MalformedJwtException e) {
            logger.error("Invalid JWT token: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            logger.error("JWT token is expired: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            logger.error("JWT token is unsupported: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            logger.error("JWT claims string is empty: {}", e.getMessage());
        }
        return false;
    }

    // ─── Pofil customer tokens ────────────────────────────────────────────────

    /**
     * Generates a customer JWT for pofil.cz.
     * Uses a dedicated signing key (see {@link JwtProperties#pflUserJwtSecret()}) that is
     * different from the admin JWT key — set {@code POFIL_JWT_SECRET} in production.
     *
     * @param email        pofil customer email (JWT subject)
     * @param maxAgeMs     token lifetime in milliseconds (should match cookie Max-Age)
     * @param tokenVersion current {@code tokenVersion} from the user document; embedded as
     *                     the {@code tv} claim so logout/password-reset can invalidate old tokens
     */
    public String generatePflUserToken(String email, long maxAgeMs, long tokenVersion) {
        return Jwts.builder()
            .subject(email)
            .claim("type", "pofil_user")
            .claim("tv", tokenVersion)
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + maxAgeMs))
            .signWith(pflUserKey())
            .compact();
    }

    /**
     * Validates a pofil customer cookie token (signed with the pofil-user key).
     * Returns {@code false} for any validation failure, including tokens signed with the wrong key.
     */
    public boolean validatePflUserToken(String token) {
        try {
            Jwts.parser().verifyWith(pflUserKey()).build().parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Returns the email (subject) from a pofil customer token, or {@code null} on failure.
     */
    public String getEmailFromPflUserToken(String token) {
        try {
            return Jwts.parser().verifyWith(pflUserKey()).build()
                .parseSignedClaims(token).getPayload().getSubject();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Returns the {@code tv} (tokenVersion) claim from a pofil customer token,
     * or {@code null} if absent or on parse failure.
     */
    public Long getPflUserTokenVersion(String token) {
        try {
            return Jwts.parser().verifyWith(pflUserKey()).build()
                .parseSignedClaims(token).getPayload().get("tv", Long.class);
        } catch (Exception e) {
            return null;
        }
    }

    // ─── private helpers ──────────────────────────────────────────────────────

    private SecretKey key() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.jwtSecret()));
    }

    /**
     * Signing key for pofil customer JWTs.
     * Falls back to the admin key when {@code pflUserJwtSecret} is blank (dev convenience).
     */
    private SecretKey pflUserKey() {
        String s = jwtProperties.pflUserJwtSecret();
        if (s != null && !s.isBlank()) {
            return Keys.hmacShaKeyFor(Decoders.BASE64.decode(s));
        }
        return key(); // dev fallback — set POFIL_JWT_SECRET in production
    }
}
