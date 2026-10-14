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
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import cz.antik.newsletter.configuration.AppEmailProperties;
import cz.antik.newsletter.configuration.AppPofilMailingProperties;
import cz.antik.newsletter.configuration.AppPofilProperties;
import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;
import cz.antik.newsletter.repository.pofil.PFLUserRepository;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;

/**
 * Sends registration-confirmation emails to pofil users who have not yet received one.
 *
 * Activation conditions:
 *  - Spring profile "pofil-mailing" must be active
 *  - app.pofil.mailing.confirm-users=true
 *
 * Safety guard: if app.pofil.web-url contains "localhost" and profile "local" is NOT active,
 * the run is refused with an error to prevent accidentally sending prod emails against a local URL.
 *
 * Rate limit: ≤10 emails/second (100 ms sleep between each send).
 */
@Component
@Profile("pofil-mailing")
@RequiredArgsConstructor
public class PFLUserConfirmationRunner implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(PFLUserConfirmationRunner.class);
    private static final String CONTENT_TYPE = "text/html; charset=utf-8";
    private static final String CONFIRMATION_SUBJECT = "Potvrzení registrace — pofil.cz";

    private static final String EMAIL_TEMPLATE = """
        <!DOCTYPE html>
        <html>
        <head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"></head>
        <body style="margin:0;padding:0;background-color:#f5f0eb;font-family:Georgia,'Times New Roman',serif;">
          <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:#f5f0eb;padding:40px 20px;">
            <tr><td align="center">
              <table width="600" cellpadding="0" cellspacing="0" style="background-color:#ffffff;border:1px solid #d4c8b8;max-width:600px;width:100%%;">
                <tr>
                  <td style="background-color:#2c2416;padding:32px 40px;text-align:center;">
                    <h1 style="margin:0;color:#d4a853;font-family:Georgia,serif;font-size:28px;letter-spacing:2px;">POFIL.CZ</h1>
                    <p style="margin:8px 0 0;color:#9d8b70;font-size:12px;letter-spacing:3px;text-transform:uppercase;">Vintage pohlednice od roku 2007</p>
                  </td>
                </tr>
                <tr>
                  <td style="padding:40px 40px 32px;">
                    <h2 style="margin:0 0 20px;color:#2c2416;font-size:22px;font-weight:normal;">Potvrzení registrace</h2>
                    <p style="margin:0 0 16px;color:#4a3f2f;line-height:1.7;font-size:15px;">Vážený zákazníku,</p>
                    <p style="margin:0 0 16px;color:#4a3f2f;line-height:1.7;font-size:15px;">
                      spouštíme <strong>nový web pofil.cz</strong> a přenesli jsme vaši registraci ze starého webu.
                      Prosíme vás o potvrzení vaší e-mailové adresy, aby váš účet zůstal aktivní.
                    </p>
                    <p style="margin:0 0 24px;color:#4a3f2f;line-height:1.7;font-size:15px;">
                      Vaše heslo zůstává <strong>stejné jako doposud</strong> — žádnou změnu provádět nemusíte.
                    </p>
                    <table cellpadding="0" cellspacing="0" style="margin:32px 0;">
                      <tr>
                        <td align="center" bgcolor="#2c2416" style="border-radius:2px;">
                          <a href="{LINK}" style="display:inline-block;padding:16px 40px;color:#d4a853;font-family:Georgia,serif;font-size:15px;text-decoration:none;letter-spacing:1px;font-weight:bold;">
                            Potvrdit registraci
                          </a>
                        </td>
                      </tr>
                    </table>
                    <p style="margin:0 0 6px;color:#8a7a65;font-size:12px;line-height:1.6;">Pokud tlačítko nefunguje, zkopírujte tento odkaz do prohlížeče:</p>
                    <p style="margin:0 0 24px;color:#8a7a65;font-size:12px;word-break:break-all;">
                      <a href="{LINK}" style="color:#8a7a65;">{LINK}</a>
                    </p>
                    <p style="margin:24px 0 0;color:#8a7a65;font-size:12px;line-height:1.6;border-top:1px solid #e8e0d4;padding-top:20px;">
                      Pokud jste si registraci nevytvářeli, tento e-mail ignorujte — váš účet zůstane nedotčen.
                    </p>
                  </td>
                </tr>
                <tr>
                  <td style="background-color:#f5f0eb;padding:20px 40px;border-top:1px solid #e0d8cc;text-align:center;">
                    <p style="margin:0;color:#9d8b70;font-size:11px;letter-spacing:1px;">© pofil.cz — Největší sbírka vintage pohlednic</p>
                  </td>
                </tr>
              </table>
            </td></tr>
          </table>
        </body>
        </html>
        """;

    private final AppPofilMailingProperties mailingProperties;
    private final AppPofilProperties pofilProperties;
    private final AppEmailProperties emailProperties;
    private final PFLUserRepository userRepository;
    private final MongoTemplate mongoTemplate;
    private final JavaMailSender emailSender;
    private final Environment environment;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!mailingProperties.confirmUsers()) {
            logger.info("PFLUserConfirmationRunner: app.pofil.mailing.confirm-users=false — skipping");
            return;
        }

        // Safety guard: refuse to send against a localhost URL unless the "local" profile is active
        String webUrl = pofilProperties.webUrl();
        if (webUrl != null && webUrl.contains("localhost")) {
            boolean localProfileActive = Arrays.asList(environment.getActiveProfiles()).contains("local");
            if (!localProfileActive) {
                throw new IllegalStateException(
                    "PFLUserConfirmationRunner: app.pofil.web-url contains 'localhost' but profile 'local' is not active. " +
                    "Refusing to send confirmation emails. Check your configuration.");
            }
        }

        logger.info("PFLUserConfirmationRunner: starting confirmation email batch");

        // Find all users that have NOT yet received a confirmation email
        List<PFLUserDAO> users = mongoTemplate.find(
            new Query(Criteria.where("confirmationSentAt").exists(false)),
            PFLUserDAO.class);

        int sent = 0;
        int skipped = 0;

        for (PFLUserDAO user : users) {
            if (user.getEmail() == null || user.getEmail().isBlank()) {
                skipped++;
                continue;
            }

            // Generate token only if not already present
            String token = user.getConfirmationToken();
            if (token == null || token.isBlank()) {
                token = UUID.randomUUID().toString();
                mongoTemplate.updateFirst(
                    new Query(Criteria.where("_id").is(user.getId())),
                    new Update().set("confirmationToken", token),
                    PFLUserDAO.class);
            }

            String link = webUrl + "/confirm-registration?token=" + token;
            String body = EMAIL_TEMPLATE.replace("{LINK}", link);

            try {
                MimeMessage message = emailSender.createMimeMessage();
                message.setFrom(emailProperties.sendReservationsFrom());
                message.setRecipients(MimeMessage.RecipientType.TO, user.getEmail());
                message.setSubject(CONFIRMATION_SUBJECT);
                message.setContent(body, CONTENT_TYPE);
                emailSender.send(message);

                // Mark as sent atomically
                mongoTemplate.updateFirst(
                    new Query(Criteria.where("_id").is(user.getId())),
                    new Update().set("confirmationSentAt", Instant.now().getEpochSecond()),
                    PFLUserDAO.class);

                sent++;
                logger.info("Confirmation email sent to {}", user.getEmail());

                // Rate limit: max 10/s
                Thread.sleep(100);
            } catch (Exception e) {
                logger.error("Failed to send confirmation to {}: {}", user.getEmail(), e.getMessage());
            }
        }

        logger.info("PFLUserConfirmationRunner: finished — sent={}, skipped={}", sent, skipped);
    }
}
