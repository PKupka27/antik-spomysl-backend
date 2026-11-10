package cz.antik.newsletter.runner.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;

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
 * <p><strong>Eligible recipients:</strong> users who have {@code announcementSentAt} not set,
 * have an e-mail address, have a password set, and whose {@code lastLoginAt} timestamp
 * (format "DD.MM.YYYY HH:MM:SS") falls within the last two years.
 * Users with {@code lastLoginAt} null or "Nepřihlášen" are excluded.
 *
 * <p><strong>Safety guard:</strong> if {@code app.pofil.web-url} contains "localhost" and
 * profile "local" is NOT active, the run is refused to prevent accidentally hitting a local
 * URL in a production deployment.
 *
 * <p><strong>Rate limit:</strong> ≤ 10 emails/second (100 ms sleep between sends).
 *
 * <p>The legacy confirm-users flag ({@code app.pofil.mailing.confirm-users}) and the
 * {@code /pofil/users/confirm/{token}} endpoint are kept for backward compatibility
 * but are no longer linked from anywhere.
 */
@Component
@Profile("pofil-mailing")
@RequiredArgsConstructor
public class PFLUserConfirmationRunner implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(PFLUserConfirmationRunner.class);
    private static final String CONTENT_TYPE = "text/html; charset=utf-8";
    private static final String ANNOUNCEMENT_SUBJECT =
            "Nový web pofil.cz \u2013 přihlaste se se svým dosavadním heslem";

    private static final DateTimeFormatter LAST_LOGIN_FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
    private static final ZoneId PRAGUE = ZoneId.of("Europe/Prague");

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

        // Query: announcementSentAt not set + e-mail present + password set
        List<PFLUserDAO> candidates = mongoTemplate.find(
            new Query(Criteria.where("announcementSentAt").exists(false)
                .and("email").exists(true).ne(null)
                .and("password").exists(true).ne(null)),
            PFLUserDAO.class);

        // Filter: lastLoginAt within the last 2 years (format "DD.MM.YYYY HH:MM:SS")
        List<PFLUserDAO> eligible = candidates.stream()
            .filter(u -> isActiveWithinTwoYears(u.getLastLoginAt()))
            .toList();

        logger.info("PFLUserConfirmationRunner: candidates={}, eligible (active ≤2 years)={}",
            candidates.size(), eligible.size());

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
                logger.error("PFLUserConfirmationRunner: send failed (total failed={}): {}", failed, e.getMessage());
            }
        }

        logger.info("PFLUserConfirmationRunner: finished — sent={}, failed={}", sent, failed);
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

    /**
     * Returns true when {@code lastLoginAt} represents a timestamp within the last 730 days.
     * Returns false for null, blank, "Nepřihlášen", or any unparseable value.
     */
    private static boolean isActiveWithinTwoYears(String lastLoginAt) {
        if (lastLoginAt == null || lastLoginAt.isBlank()) return false;
        if (lastLoginAt.startsWith("Nep")) return false; // "Nepřihlášen" prefix
        try {
            LocalDateTime dt = LocalDateTime.parse(lastLoginAt.trim(), LAST_LOGIN_FMT);
            Instant loginInstant = dt.atZone(PRAGUE).toInstant();
            Instant twoYearsAgo = Instant.now().minus(730, ChronoUnit.DAYS);
            return loginInstant.isAfter(twoYearsAgo);
        } catch (Exception e) {
            logger.debug("PFLUserConfirmationRunner: could not parse lastLoginAt '{}', excluding", lastLoginAt);
            return false;
        }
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
