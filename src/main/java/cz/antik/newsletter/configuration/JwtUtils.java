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

    /**
     * Generates a customer JWT for pofil.cz with a custom TTL and a {@code type=pofil_user} claim
     * so it can be distinguished from admin tokens in the cookie filter.
     *
     * @param email      pofil customer email (used as JWT subject)
     * @param maxAgeMs   token lifetime in milliseconds (matches cookie Max-Age)
     */
    public String generatePflUserToken(String email, long maxAgeMs) {
        return Jwts.builder()
            .subject(email)
            .claim("type", "pofil_user")
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + maxAgeMs))
            .signWith(key())
            .compact();
    }

    /**
     * Returns the value of the {@code type} claim from a token, or {@code null} if absent or invalid.
     */
    public String getTypeClaimFromToken(String token) {
        try {
            return Jwts.parser().verifyWith(key()).build()
                .parseSignedClaims(token).getPayload().get("type", String.class);
        } catch (Exception e) {
            return null;
        }
    }

    private SecretKey key() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.jwtSecret()));
    }

    public String getUserNameFromJwtToken(String token) {
        return Jwts.parser().verifyWith(key()).build()
            .parseSignedClaims(token).getPayload().getSubject();
    }

    public boolean validateJwtToken(String authToken) {
        try {
            Jwts.parser().verifyWith(key()).build().parseSignedClaims(authToken);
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
}
