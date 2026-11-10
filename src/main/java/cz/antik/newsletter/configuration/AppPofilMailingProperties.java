package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.pofil.mailing")
public record AppPofilMailingProperties(
    /**
     * Legacy confirmation-email runner flag (kept for backward compatibility).
     * Kept at false — no bulk confirmation emails are sent.
     */
    @DefaultValue("false") boolean confirmUsers,
    /**
     * When true (and profile "pofil-mailing" is active), the runner will send new-site
     * announcement emails to eligible users who have not yet received one.
     * Default: false — must be set explicitly to trigger a send run.
     */
    @DefaultValue("false") boolean announceNewSite,
    /**
     * When true (default), the runner only logs the number of eligible recipients
     * and exits without sending any emails or modifying the database.
     * Set to false only after verifying the dry-run count looks correct.
     */
    @DefaultValue("true") boolean dryRun
) {}
