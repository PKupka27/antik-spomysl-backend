package cz.antik.newsletter.runner.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import cz.antik.newsletter.configuration.AppEmailProperties;
import cz.antik.newsletter.configuration.AppPofilMailingProperties;
import cz.antik.newsletter.configuration.AppPofilMailProperties;
import cz.antik.newsletter.configuration.AppPofilProperties;
import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;
import cz.antik.newsletter.repository.pofil.PFLUserRepository;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;

/**
 * Sends a one-time new-site announcement email to eligible pofil users.
 *
 * <p>Announcement subject: "Nový web pofil.cz – přihlaste se se svým dosavadním heslem"
 *
 * <p><strong>Activation conditions:</strong>
 * <ul>
 *   <li>Spring profile {@code pofil-mailing} must be active</li>
 *   <li>{@code app.pofil.mailing.announce-new-site=true}</li>
 *   <li>{@code app.pofil.mailing.dry-run=false} (default is {@code true} — only counts, never sends)</li>
 *   <li>{@code pofil.mail.enabled=true}</li>
 * </ul>
 *
 * <p><strong>Eligible recipients:</strong> all users who have {@code announcementSentAt} not set
 * and have a valid e-mail address. Users without a password or login history are included.
 * Users in the exclude-ids list are skipped.
 *
 * <p><strong>Exclude IDs:</strong> set either {@code pofil.announcement.exclude-ids-file}
 * (path to a file, one Integer ID per line, {@code #} comments supported) or
 * {@code pofil.announcement.exclude-ids} (comma-separated inline list). Both are merged.
 *
 * <p><strong>Safety guard:</strong> if {@code app.pofil.web-url} contains "localhost" and
 * profile "local" is NOT active, the run is refused.
 *
 * <p><strong>Rate limit:</strong> ≤ 10 emails/second (100 ms sleep between sends).
 *
 * <p>The legacy confirm-users flag ({@code app.pofil.mailing.confirm-users}) and the
 * {@code /pofil/users/confirm/{token}} endpoint are kept for backward compatibility.
 */
@Component
@Profile("pofil-mailing")
@RequiredArgsConstructor
public class PFLUserConfirmationRunner implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(PFLUserConfirmationRunner.class);
    private static final String CONTENT_TYPE = "text/html; charset=utf-8";
    private static final String ANNOUNCEMENT_SUBJECT =
            "Nový web pofil.cz \u2013 přihlaste se se svým dosavadním heslem";

    private static final String EMAIL_TEMPLATE = """
        <!DOCTYPE html>
        <html>
        <head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"></head>
        <body style="margin:0;padding:0;background-color:#f5f0eb;font-family:Georgia,'Times New Roman',serif;">
          <table width="100%" cellpadding="0" cellspacing="0" style="background-color:#f5f0eb;padding:40px 20px;">
            <tr><td align="center">
              <table width="600" cellpadding="0" cellspacing="0" style="background-color:#ffffff;border:1px solid #d4c8b8;max-width:600px;width:100%;">
                <tr>
                  <td style="background-color:#2c2416;padding:32px 40px;text-align:center;">
                    <h1 style="margin:0;color:#d4a853;font-family:Georgia,serif;font-size:28px;letter-spacing:2px;">POFIL.CZ</h1>
                    <p style="margin:8px 0 0;color:#9d8b70;font-size:12px;letter-spacing:3px;text-transform:uppercase;">Vintage pohlednice od roku 2007</p>
                  </td>
                </tr>
                <tr>
                  <td style="padding:40px 40px 32px;">
                    <h2 style="margin:0 0 20px;color:#2c2416;font-size:22px;font-weight:normal;">Nový web pofil.cz</h2>
                    <p style="margin:0 0 16px;color:#4a3f2f;line-height:1.7;font-size:15px;">Vážený zákazníku,</p>
                    <p style="margin:0 0 16px;color:#4a3f2f;line-height:1.7;font-size:15px;">
                      spustili jsme <strong>nový web pofil.cz</strong>. Váš účet jsme přenesli ze starého webu
                      &ndash; přihlásit se můžete se <strong>stejným e-mailem a heslem</strong> jako dříve.
                    </p>
                    <p style="margin:0 0 24px;color:#4a3f2f;line-height:1.7;font-size:15px;">
                      Pokud si heslo nepamatujete, použijte funkci
                      <a href="{FORGOT_URL}" style="color:#4a3f2f;">Zapomenuté heslo</a>.
                    </p>
                    <table cellpadding="0" cellspacing="0" style="margin:32px 0;">
                      <tr>
                        <td align="center" bgcolor="#2c2416" style="border-radius:2px;">
                          <a href="{LOGIN_URL}" style="display:inline-block;padding:16px 40px;color:#d4a853;font-family:Georgia,serif;font-size:15px;text-decoration:none;letter-spacing:1px;font-weight:bold;">
                            Přihlásit se
                          </a>
                        </td>
                      </tr>
                    </table>
                  </td>
                </tr>
                <tr>
                  <td style="background-color:#f5f0eb;padding:20px 40px;border-top:1px solid #e0d8cc;text-align:center;">
                    <p style="margin:0;color:#9d8b70;font-size:11px;letter-spacing:1px;">&copy; pofil.cz &mdash; Největší sbírka vintage pohlednic</p>
                  </td>
                </tr>
              </table>
            </td></tr>
          </table>
        </body>
        </html>
        """;

    private final AppPofilMailingProperties mailingProperties;
    private final AppPofilMailProperties mailProps;
    private final AppPofilProperties pofilProperties;
    private final AppEmailProperties emailProperties;
    private final MongoTemplate mongoTemplate;
    private final JavaMailSender emailSender;
    private final Environment environment;
    // Injected only to satisfy Spring's dependency scan; not called in this runner.
    @SuppressWarnings("unused")
    private final PFLUserRepository userRepository;

    /** Path to a file containing one integer user ID per line to exclude. */
    @Value("${pofil.announcement.exclude-ids-file:}")
    private String excludeIdsFile;

    /** Comma-separated integer user IDs to exclude (alternative to file). */
    @Value("${pofil.announcement.exclude-ids:}")
    private String excludeIdsInline;

    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!mailingProperties.announceNewSite()) {
            logger.info("PFLUserConfirmationRunner: app.pofil.mailing.announce-new-site=false — skipping");
            return;
        }

        // Safety guard: refuse to run against a localhost URL unless profile "local" is active
        String webUrl = pofilProperties.webUrl();
        if (webUrl != null && webUrl.contains("localhost")) {
            boolean localProfileActive = Arrays.asList(environment.getActiveProfiles()).contains("local");
            if (!localProfileActive) {
                throw new IllegalStateException(
                    "PFLUserConfirmationRunner: app.pofil.web-url contains 'localhost' but " +
                    "profile 'local' is not active. Refusing to send announcement emails.");
            }
        }

        Set<Integer> excludedIds = loadExcludeIds(excludeIdsFile, excludeIdsInline);

        // Fetch all users that have an e-mail; further filtering done in filterCandidates()
        List<PFLUserDAO> allWithEmail = mongoTemplate.find(
            new Query(Criteria.where("email").exists(true).ne(null)),
            PFLUserDAO.class);

        FilterResult result = filterCandidates(allWithEmail, excludedIds);

        logger.info("PFLUserConfirmationRunner stats — total: {}, excluded by ID: {}, " +
            "already sent: {}, bounced: {}, invalid email: {}, to send: {}",
            result.total(), result.excludedById(), result.alreadySent(),
            result.bounced(), result.invalidEmail(), result.eligible().size());

        if (mailingProperties.dryRun()) {
            logger.info("PFLUserConfirmationRunner: dry-run=true — no emails sent. " +
                "Set app.pofil.mailing.dry-run=false to proceed.");
            return;
        }

        if (!mailProps.enabled()) {
            logger.warn("PFLUserConfirmationRunner: pofil.mail.enabled=false — aborting, no emails sent.");
            return;
        }

        String loginUrl = webUrl + "/prihlasit";
        String forgotUrl = webUrl + "/zapomenute-heslo";
        int sent = 0;
        int failed = 0;
        List<PFLUserDAO> eligible = result.eligible();

        for (PFLUserDAO user : eligible) {
            try {
                sendAnnouncement(user.getEmail(), loginUrl, forgotUrl);

                mongoTemplate.updateFirst(
                    new Query(Criteria.where("_id").is(user.getId())),
                    new Update().set("announcementSentAt", Instant.now().getEpochSecond()),
                    PFLUserDAO.class);

                sent++;
                logger.debug("PFLUserConfirmationRunner: sent [{}/{}]", sent, eligible.size());
                Thread.sleep(100); // ≤ 10 emails/second
            } catch (Exception e) {
                failed++;
                logger.error("PFLUserConfirmationRunner: send failed for user {} (total failed={}): {}",
                    user.getId(), failed, e.getMessage());
            }
        }

        logger.info("PFLUserConfirmationRunner: finished — sent={}, failed={}", sent, failed);
    }

    // ─── filter logic (package-private for unit tests) ───────────────────────

    /**
     * Immutable result of the user-filter pass.
     * Exposed package-private so unit tests can call {@link #filterCandidates} directly.
     */
    record FilterResult(
        int total,
        int excludedById,
        int alreadySent,
        int invalidEmail,
        int bounced,
        List<PFLUserDAO> eligible
    ) {}

    /**
     * Applies all in-memory filters and returns a {@link FilterResult}.
     * Order of precedence: exclude-id check → already-sent check → email validation.
     */
    static FilterResult filterCandidates(List<PFLUserDAO> all, Set<Integer> excludedIds) {
        int excludedById = 0, alreadySent = 0, invalidEmail = 0, bounced = 0;
        List<PFLUserDAO> eligible = new ArrayList<>();

        for (PFLUserDAO u : all) {
            if (excludedIds.contains(u.getId())) {
                excludedById++;
                continue;
            }
            if (u.getAnnouncementSentAt() != null) {
                alreadySent++;
                continue;
            }
            if (Boolean.TRUE.equals(u.getEmailBounced())) {
                logger.debug("PFLUserConfirmationRunner: user {} — emailBounced=true ({}), skipping",
                    u.getId(), u.getEmailBounceType());
                bounced++;
                continue;
            }
            if (!isValidEmail(u.getEmail())) {
                logger.debug("PFLUserConfirmationRunner: user {} — invalid email, skipping", u.getId());
                invalidEmail++;
                continue;
            }
            eligible.add(u);
        }

        return new FilterResult(all.size(), excludedById, alreadySent, invalidEmail, bounced, eligible);
    }

    /**
     * Minimal e-mail sanity check: non-blank, contains {@literal @}, and the domain part
     * contains a dot. Does NOT perform RFC-5321 full validation — just rejects obvious junk.
     */
    static boolean isValidEmail(String email) {
        if (email == null || email.isBlank()) return false;
        String trimmed = email.trim();
        int at = trimmed.indexOf('@');
        if (at < 1) return false;                   // local part must be non-empty
        String domain = trimmed.substring(at + 1);
        return domain.contains(".") && domain.length() > 2;
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

    /**
     * Loads the set of excluded user IDs from the optional file and/or inline config.
     * File format: one integer ID per line; lines starting with {@code #} and blank lines ignored.
     */
    private Set<Integer> loadExcludeIds(String filePath, String inline) {
        Set<Integer> ids = new HashSet<>();

        if (inline != null && !inline.isBlank()) {
            for (String token : inline.split(",")) {
                String t = token.trim();
                if (t.isEmpty()) continue;
                try {
                    ids.add(Integer.parseInt(t));
                } catch (NumberFormatException e) {
                    logger.warn("PFLUserConfirmationRunner: ignore non-integer exclude-id '{}'", t);
                }
            }
        }

        if (filePath != null && !filePath.isBlank()) {
            Path path = Path.of(filePath);
            try {
                Files.readAllLines(path).stream()
                    .map(String::trim)
                    .filter(l -> !l.isEmpty() && !l.startsWith("#"))
                    .forEach(l -> {
                        try {
                            ids.add(Integer.parseInt(l));
                        } catch (NumberFormatException e) {
                            logger.warn("PFLUserConfirmationRunner: ignore non-integer line '{}' in {}", l, path);
                        }
                    });
                logger.info("PFLUserConfirmationRunner: loaded {} exclude IDs from {}", ids.size(), path);
            } catch (IOException e) {
                logger.warn("PFLUserConfirmationRunner: could not read exclude-ids-file '{}': {}",
                    filePath, e.getMessage());
            }
        }

        if (!ids.isEmpty()) {
            logger.info("PFLUserConfirmationRunner: excluding {} user IDs", ids.size());
        }
        return ids;
    }

    private void sendAnnouncement(String recipientEmail, String loginUrl, String forgotUrl) throws Exception {
        String body = EMAIL_TEMPLATE
            .replace("{LOGIN_URL}", loginUrl)
            .replace("{FORGOT_URL}", forgotUrl);

        String effectiveTo = mailProps.redirectAllTo() != null ? mailProps.redirectAllTo() : recipientEmail;
        String from = mailProps.from() != null ? mailProps.from() : emailProperties.sendReservationsFrom();

        MimeMessage message = emailSender.createMimeMessage();
        message.setFrom(new InternetAddress(from, mailProps.fromName(), "UTF-8"));
        message.setRecipients(MimeMessage.RecipientType.TO, effectiveTo);
        if (mailProps.replyTo() != null) {
            message.setReplyTo(InternetAddress.parse(mailProps.replyTo()));
        }
        message.setSubject(ANNOUNCEMENT_SUBJECT, "UTF-8");
        message.setContent(body, CONTENT_TYPE);
        emailSender.send(message);
    }
}
