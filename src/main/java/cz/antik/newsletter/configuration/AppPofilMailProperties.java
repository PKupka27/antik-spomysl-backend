package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("pofil.mail")
public record AppPofilMailProperties(
    /**
     * When false (default), emails are not sent — subject is only logged at INFO.
     * Set to true in production.
     */
    @DefaultValue("false") boolean enabled,
    /**
     * From address for pofil emails. When null, falls back to app.email.sendReservationsFrom.
     */
    String from,
    /** Display name in the From header. */
    @DefaultValue("pofil.cz") String fromName,
    /** Reply-To address. When null, no Reply-To header is set. */
    String replyTo,
    /**
     * Shop notification address. When null, falls back to app.email.sendTo.
     */
    String shopTo,
    /**
     * When set, ALL outgoing pofil emails are redirected to this address (testing).
     * CC recipients are suppressed when redirect is active.
     */
    String redirectAllTo,
    /** Days from order creation until payment is due (DATUMSPLATNOSTI / SPLATNOST). */
    @DefaultValue("7") int paymentDueDays
) {
    /** Prázdná hodnota (např. {@code ${POFIL_MAIL_REDIRECT_ALL_TO:}}) = přesměrování vypnuto. */
    public AppPofilMailProperties {
        if (redirectAllTo != null && redirectAllTo.isBlank()) redirectAllTo = null;
    }
}
