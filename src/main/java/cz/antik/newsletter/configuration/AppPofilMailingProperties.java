package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.pofil.mailing")
public record AppPofilMailingProperties(
    /**
     * When true (and profile "pofil-mailing" is active), the confirmation-email runner
     * will send emails to all pofil users who have not yet received a confirmation email.
     */
    @DefaultValue("false") boolean confirmUsers
) {}
