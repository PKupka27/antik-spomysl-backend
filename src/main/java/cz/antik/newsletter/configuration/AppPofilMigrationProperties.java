package cz.antik.newsletter.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.pofil.migration")
public record AppPofilMigrationProperties(
    /**
     * When true (and profile "pofil-migration" is active), one-time runner hashes any
     * plaintext passwords in pflUsers. Safe to run repeatedly — already-BCrypt values
     * are skipped. Default: false (must be explicitly enabled).
     */
    @DefaultValue("false") boolean hashPasswords
) {}
