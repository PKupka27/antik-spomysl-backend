package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration for pofil customer authentication (httpOnly JWT cookie + reset-password mail gate).
 *
 * <p>Production checklist before enabling reset-password mail:
 * <ul>
 *   <li>{@code pofil.mail.enabled=true}</li>
 *   <li>{@code pofil.mail.from} set to an {@code @pofil.cz} address</li>
 *   <li>{@code pofil.auth.reset-password-mail-enabled=true}</li>
 * </ul>
 */
@ConfigurationProperties("pofil.auth")
public record AppPofilAuthProperties(
    /** Name of the httpOnly cookie that carries the pofil customer JWT. */
    @DefaultValue("pofil_auth") String cookieName,
    /**
     * Cookie max-age in seconds. Default: 30 days.
     * The JWT itself expires at the same time.
     */
    @DefaultValue("2592000") int cookieMaxAgeSeconds,
    /**
     * Set {@code Secure} flag on the auth cookie.
     * Must be {@code true} in production (HTTPS). Can be {@code false} for local HTTP dev.
     * Override via env {@code POFIL_AUTH_COOKIE_SECURE=true}.
     */
    @DefaultValue("false") boolean cookieSecure,
    /**
     * When false (default), the forgot-password endpoint silently skips the email send
     * and only generates + stores the reset token.
     *
     * <p>Enable only after:
     * <ol>
     *   <li>{@code pofil.mail.enabled=true}</li>
     *   <li>{@code pofil.mail.from} is set to an {@code @pofil.cz} address</li>
     *   <li>{@code app.pofil.web-url} points to {@code https://pofil.cz}</li>
     * </ol>
     */
    @DefaultValue("false") boolean resetPasswordMailEnabled,
    /**
     * Reset-token TTL in seconds. Default: 2 hours.
     */
    @DefaultValue("7200") int resetTokenTtlSeconds,
    /**
     * When true (default), a welcome email is sent to newly registered customers.
     * Requires {@code pofil.mail.enabled=true} to actually send.
     * Override via env {@code POFIL_AUTH_REGISTER_MAIL_ENABLED=false}.
     */
    @DefaultValue("true") boolean registerMailEnabled
) {}
