package cz.antik.newsletter.runner.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

import cz.antik.newsletter.configuration.AppPofilMigrationProperties;
import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;
import lombok.RequiredArgsConstructor;

/**
 * One-time idempotent migration that BCrypt-hashes plaintext passwords imported from the old site.
 *
 * <h2>Activation conditions</h2>
 * <ol>
 *   <li>Spring profile {@code pofil-migration} must be active.</li>
 *   <li>{@code app.pofil.migration.hash-passwords=true}</li>
 * </ol>
 *
 * <h2>Algorithm</h2>
 * <ul>
 *   <li>Fetches users whose {@code password} field is non-null and non-blank.</li>
 *   <li>Skips any value that already looks like a BCrypt hash ({@code $2a$}, {@code $2b$}, {@code $2y$} prefix).</li>
 *   <li>Hashes the remaining (plaintext) values with {@link PasswordEncoder} (BCrypt, strength 12)
 *       and writes back to MongoDB atomically.</li>
 *   <li>Password values are NEVER logged at any log level.</li>
 *   <li>Accounts with no password ({@code password} null or blank) are silently skipped.</li>
 * </ul>
 *
 * <h2>Safety</h2>
 * Re-running the migration is safe — already-hashed values are detected by prefix and skipped
 * without touching MongoDB. Output is a single INFO line with counts.
 */
@Component
@Profile("pofil-migration")
@RequiredArgsConstructor
public class PFLPasswordMigrationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PFLPasswordMigrationRunner.class);

    private final AppPofilMigrationProperties migrationProps;
    private final MongoTemplate mongoTemplate;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        if (!migrationProps.hashPasswords()) {
            log.info("PFLPasswordMigrationRunner: app.pofil.migration.hash-passwords=false — skipping");
            return;
        }

        log.info("PFLPasswordMigrationRunner: starting BCrypt migration of plaintext passwords");

        // Only fetch users who have a password field stored
        Query q = new Query(Criteria.where("password").exists(true).ne(null).ne(""));
        List<PFLUserDAO> users = mongoTemplate.find(q, PFLUserDAO.class);

        int hashed  = 0;
        int skipped = 0;
        int errors  = 0;

        for (PFLUserDAO user : users) {
            String pwd = user.getPassword();
            if (pwd == null || pwd.isBlank()) {
                skipped++;
                continue;
            }
            if (isBCrypt(pwd)) {
                skipped++;
                continue;
            }
            try {
                String encoded = passwordEncoder.encode(pwd);
                mongoTemplate.updateFirst(
                    new Query(Criteria.where("_id").is(user.getId())),
                    new Update().set("password", encoded),
                    PFLUserDAO.class
                );
                hashed++;
            } catch (Exception e) {
                errors++;
                log.error("PFLPasswordMigrationRunner: failed to hash password for user id={}: {}",
                    user.getId(), e.getMessage());
            }
        }

        log.info("PFLPasswordMigrationRunner: finished — hashed={}, skipped (already BCrypt or no password)={}, errors={}",
            hashed, skipped, errors);
    }

    /** BCrypt hashes start with $2a$, $2b$, or $2y$ followed by $ and the cost factor. */
    static boolean isBCrypt(String value) {
        return value != null && (value.startsWith("$2a$") || value.startsWith("$2b$") || value.startsWith("$2y$"));
    }
}
