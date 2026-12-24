package cz.antik.newsletter.configuration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import java.util.ArrayList;
import java.util.List;

/**
 * Fails application startup when a secret that must come from the environment is missing.
 * <p>
 * Spring's configuration-properties binder leaves unresolvable placeholders such as
 * {@code ${SPRING_MAIL_PASSWORD}} as literal text, so a missing env variable would otherwise
 * surface only on first use. {@link Environment#getProperty(String)} resolves placeholders
 * strictly, which lets us detect the problem right at startup.
 * <p>
 * Never logs the values themselves — only the property / env variable names.
 */
@Configuration
public class RequiredSecretsValidator {

    private static final Logger logger = LoggerFactory.getLogger(RequiredSecretsValidator.class);

    /** property key → env variable that is expected to provide it. */
    private static final List<String[]> REQUIRED = List.of(
        new String[] {"spring.mongodb.uri", "SPRING_MONGODB_URI"},
        new String[] {"spring.mail.username", "SPRING_MAIL_USERNAME"},
        new String[] {"spring.mail.password", "SPRING_MAIL_PASSWORD"},
        new String[] {"spring.ai.google.genai.api-key", "SPRING_AI_GOOGLE_GENAI_API_KEY"},
        new String[] {"openai.api.key", "OPENAI_API_KEY"},
        new String[] {"bezkoder.app.jwtSecret", "BEZKODER_APP_JWTSECRET"}
    );

    public RequiredSecretsValidator(Environment environment) {
        List<String> missing = new ArrayList<>();
        for (String[] entry : REQUIRED) {
            if (isBlank(environment, entry[0])) {
                missing.add(entry[1] + " (" + entry[0] + ")");
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                "Missing required environment variables: " + String.join(", ", missing));
        }

        if (environment.acceptsProfiles(Profiles.of("admin")) && isBlank(environment, "bezkoder.app.pfl-user-jwt-secret")) {
            logger.warn("POFIL_JWT_SECRET is not set — pofil customer JWTs are signed with the admin key "
                            + "(BEZKODER_APP_JWTSECRET). Set a distinct POFIL_JWT_SECRET in production.");
        }
    }

    private static boolean isBlank(Environment environment, String key) {
        try {
            String value = environment.getProperty(key);
            return value == null || value.isBlank();
        } catch (IllegalArgumentException unresolvablePlaceholder) {
            return true;
        }
    }
}
