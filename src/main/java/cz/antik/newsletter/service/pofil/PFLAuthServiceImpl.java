package cz.antik.newsletter.service.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import cz.antik.newsletter.configuration.AppPofilAuthProperties;
import cz.antik.newsletter.configuration.AppPofilMailProperties;
import cz.antik.newsletter.configuration.AppPofilProperties;
import cz.antik.newsletter.configuration.JwtUtils;
import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;
import cz.antik.newsletter.model.pofil.dto.PFLMeResponse;
import cz.antik.newsletter.model.pofil.dto.PFLRegisterRequest;
import cz.antik.newsletter.repository.pofil.PFLUserRepository;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PFLAuthServiceImpl implements PFLAuthService {

    private static final Logger log = LoggerFactory.getLogger(PFLAuthServiceImpl.class);
    // Legacy pofil DB format — matches existing data and PFLUserConfirmationRunner
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter
        .ofPattern("dd.MM.yyyy HH:mm:ss")
        .withZone(ZoneId.of("Europe/Prague"));

    /** BCrypt silently truncates at 72 bytes — reject inputs that exceed this limit. */
    private static final int BCRYPT_MAX_BYTES = 72;

    private static final String WELCOME_SUBJECT = "Vítejte na pofil.cz";
    private static final String WELCOME_TEMPLATE = """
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
                    <h2 style="margin:0 0 20px;color:#2c2416;font-size:22px;font-weight:normal;">Vítejte na pofil.cz</h2>
                    <p style="margin:0 0 16px;color:#4a3f2f;line-height:1.7;font-size:15px;">Vážený zákazníku,</p>
                    <p style="margin:0 0 24px;color:#4a3f2f;line-height:1.7;font-size:15px;">
                      váš účet byl úspěšně vytvořen. Nyní máte přístup k největší sbírce vintage pohlednic na internetu.
                    </p>
                    <p style="margin:0 0 24px;color:#4a3f2f;line-height:1.7;font-size:15px;">
                      Přejeme příjemné nakupování a snad si u nás najdete pohledy, které obohatí vaši sbírku.
                    </p>
                    <p style="margin:24px 0 0;color:#8a7a65;font-size:12px;line-height:1.6;border-top:1px solid #e8e0d4;padding-top:20px;">
                      Pokud jste si u nás nezaregistroval/a účet, tento e-mail ignorujte.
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

    private static final String RESET_SUBJECT = "Resetování hesla — pofil.cz";
    private static final String RESET_TEMPLATE = """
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
                    <h2 style="margin:0 0 20px;color:#2c2416;font-size:22px;font-weight:normal;">Resetování hesla</h2>
                    <p style="margin:0 0 16px;color:#4a3f2f;line-height:1.7;font-size:15px;">Vážený zákazníku,</p>
                    <p style="margin:0 0 24px;color:#4a3f2f;line-height:1.7;font-size:15px;">
                      obdrželi jsme žádost o resetování hesla k vašemu účtu. Klikněte na tlačítko níže a nastavte si nové heslo.
                      Odkaz je platný po dobu 2 hodin.
                    </p>
                    <table cellpadding="0" cellspacing="0" style="margin:32px 0;">
                      <tr>
                        <td align="center" bgcolor="#2c2416" style="border-radius:2px;">
                          <a href="{LINK}" style="display:inline-block;padding:16px 40px;color:#d4a853;font-family:Georgia,serif;font-size:15px;text-decoration:none;letter-spacing:1px;font-weight:bold;">
                            Nastavit nové heslo
                          </a>
                        </td>
                      </tr>
                    </table>
                    <p style="margin:0 0 6px;color:#8a7a65;font-size:12px;line-height:1.6;">Pokud tlačítko nefunguje, zkopírujte tento odkaz do prohlížeče:</p>
                    <p style="margin:0 0 24px;color:#8a7a65;font-size:12px;word-break:break-all;">
                      <a href="{LINK}" style="color:#8a7a65;">{LINK}</a>
                    </p>
                    <p style="margin:24px 0 0;color:#8a7a65;font-size:12px;line-height:1.6;border-top:1px solid #e8e0d4;padding-top:20px;">
                      Pokud jste o resetování hesla nežádali, tento e-mail ignorujte — vaše heslo zůstane beze změny.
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

    private final PFLUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final AppPofilAuthProperties authProps;
    private final AppPofilMailProperties mailProps;
    private final AppPofilProperties pofilProps;
    private final PFLMailService mailService;
    private final MongoTemplate mongoTemplate;

    @Override
    public PFLMeResponse login(String email, String rawPassword, HttpServletResponse response) {
        validatePasswordBytes(rawPassword);

        String normalized = email.trim().toLowerCase();
        PFLUserDAO user = userRepository.findByEmailIgnoreCase(normalized)
            .orElseThrow(() -> new PFLAuthException("Nesprávný e-mail nebo heslo."));

        // Same error for missing password as for wrong password — prevents account enumeration
        if (user.getPassword() == null || user.getPassword().isBlank()
                || !passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new PFLAuthException("Nesprávný e-mail nebo heslo.");
        }

        // Update login stats — best-effort, never fails the login
        try {
            String now = DT_FMT.format(Instant.now());
            mongoTemplate.updateFirst(
                new Query(Criteria.where("_id").is(user.getId())),
                new Update().set("lastLoginAt", now).inc("loginCount", 1L),
                PFLUserDAO.class
            );
        } catch (Exception e) {
            log.warn("Failed to update lastLoginAt for user {}: {}", user.getId(), e.getMessage());
        }

        long tokenVersion = user.getTokenVersion() != null ? user.getTokenVersion() : 0L;
        long maxAgeMs = (long) authProps.cookieMaxAgeSeconds() * 1000L;
        String token = jwtUtils.generatePflUserToken(normalized, maxAgeMs, tokenVersion);
        addAuthCookie(response, token, authProps.cookieMaxAgeSeconds());

        log.info("Pofil user {} logged in", user.getId());
        return toMeResponse(user);
    }

    @Override
    public void logout(String email, HttpServletResponse response) {
        addAuthCookie(response, "", 0);
        if (email != null && !email.isBlank()) {
            try {
                String normalized = email.trim().toLowerCase();
                mongoTemplate.updateFirst(
                    new Query(Criteria.where("email").regex(
                        "^" + java.util.regex.Pattern.quote(normalized) + "$", "i")),
                    new Update().inc("tokenVersion", 1L),
                    PFLUserDAO.class
                );
            } catch (Exception e) {
                log.warn("Failed to increment tokenVersion on logout: {}", e.getMessage());
            }
        }
    }

    @Override
    public PFLMeResponse me(String email) {
        String normalized = email != null ? email.trim().toLowerCase() : email;
        PFLUserDAO user = userRepository.findByEmailIgnoreCase(normalized)
            .orElseThrow(() -> new PFLAuthException("Uživatel nenalezen."));
        return toMeResponse(user);
    }

    @Override
    public void forgotPassword(String email) {
        // Always respond the same way — do not reveal whether the email exists.
        String normalized = email.trim().toLowerCase();
        userRepository.findByEmailIgnoreCase(normalized).ifPresent(user -> {
            if (Boolean.TRUE.equals(user.getEmailBounced())) {
                log.info("Password-reset skipped — user {} is email-bounced ({})",
                    user.getId(), user.getEmailBounceType());
                return; // neutral response — same as non-existent account
            }
            String token = UUID.randomUUID().toString();
            long expiresAt = Instant.now().getEpochSecond() + authProps.resetTokenTtlSeconds();

            mongoTemplate.updateFirst(
                new Query(Criteria.where("_id").is(user.getId())),
                new Update()
                    .set("passwordResetToken", token)
                    .set("passwordResetExpiresAt", expiresAt),
                PFLUserDAO.class
            );

            if (authProps.resetPasswordMailEnabled() && mailProps.enabled()) {
                String link = pofilProps.webUrl() + "/reset-hesla?token=" + token;
                String body = RESET_TEMPLATE.replace("{LINK}", link);
                mailService.send(user.getEmail(), null, RESET_SUBJECT, body);
                log.info("Password-reset email queued for user {}", user.getId());
            } else {
                log.info("Password-reset mail disabled — token generated for user {} (not sent)", user.getId());
            }
        });
    }

    @Override
    public void resetPassword(String token, String newRawPassword) {
        validatePasswordBytes(newRawPassword);

        PFLUserDAO user = userRepository.findByPasswordResetToken(token)
            .orElseThrow(() -> new PFLAuthException("Neplatný nebo již použitý odkaz pro resetování hesla."));

        long now = Instant.now().getEpochSecond();
        if (user.getPasswordResetExpiresAt() == null || user.getPasswordResetExpiresAt() < now) {
            throw new PFLAuthException("Odkaz pro resetování hesla vypršel. Požádejte o nový.");
        }

        String encoded = passwordEncoder.encode(newRawPassword);
        mongoTemplate.updateFirst(
            new Query(Criteria.where("_id").is(user.getId())),
            new Update()
                .set("password", encoded)
                .unset("passwordResetToken")
                .unset("passwordResetExpiresAt")
                .inc("tokenVersion", 1L),  // invalidate all existing sessions
            PFLUserDAO.class
        );

        log.info("Password reset completed for user {}", user.getId());
    }

    @Override
    public void register(PFLRegisterRequest req, HttpServletResponse response) {
        // Honeypot — real users leave the hidden "website" field blank; bots fill it in
        if (req.getWebsite() != null && !req.getWebsite().isBlank()) {
            log.info("Registration honeypot triggered — discarding request");
            return; // silent discard, no error revealed to the bot
        }

        validatePasswordBytes(req.getPassword());

        String email = req.getEmail(); // already trimmed+lowercased by setter

        // If email already exists: trigger a password-reset flow and return silently.
        // Never reveal whether the address is registered — prevents account enumeration.
        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            log.info("Register attempt for existing email — sending reset link instead");
            forgotPassword(email);
            return;
        }

        String encodedPassword = passwordEncoder.encode(req.getPassword());
        String now = DT_FMT.format(Instant.now());
        String fullName = (req.getFirstName().trim() + " " + req.getLastName().trim()).strip();
        Integer newId = findNextUserId();

        PFLUserDAO user = PFLUserDAO.builder()
            .id(newId)
            .email(email)
            .password(encodedPassword)
            .name(fullName)
            .registeredAt(now)
            .loginCount(1)
            .lastLoginAt(now)
            .tokenVersion(0L)
            .language("cs")
            .currency("EUR")
            .build();

        userRepository.save(user);
        log.info("Pofil user registered (id={}, email={})", newId, email);

        // Auto-login: set auth cookie — same as after a normal login
        long maxAgeMs = (long) authProps.cookieMaxAgeSeconds() * 1000L;
        String token = jwtUtils.generatePflUserToken(email, maxAgeMs, 0L);
        addAuthCookie(response, token, authProps.cookieMaxAgeSeconds());

        // Welcome email
        if (authProps.registerMailEnabled() && mailProps.enabled()) {
            try {
                mailService.send(email, null, WELCOME_SUBJECT, WELCOME_TEMPLATE);
                log.info("Welcome email queued for user {}", newId);
            } catch (Exception e) {
                log.warn("Failed to send welcome email to user {}: {}", newId, e.getMessage());
            }
        }
    }

    /** Returns ID = max existing _id + 1. Falls back to 85017 when the collection is empty. */
    private Integer findNextUserId() {
        Query q = new Query().with(Sort.by(Sort.Direction.DESC, "_id")).limit(1);
        PFLUserDAO highest = mongoTemplate.findOne(q, PFLUserDAO.class);
        return (highest != null && highest.getId() != null) ? highest.getId() + 1 : 85017;
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

    /**
     * BCrypt truncates silently at 72 bytes — reject passwords that exceed this limit
     * with a client-visible 400 error rather than a silent truncation.
     */
    private static void validatePasswordBytes(String rawPassword) {
        if (rawPassword != null
                && rawPassword.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new IllegalArgumentException(
                "Heslo nesmí být delší než 72 bajtů (UTF-8). Použijte kratší heslo.");
        }
    }

    private void addAuthCookie(HttpServletResponse response, String value, int maxAgeSeconds) {
        ResponseCookie cookie = ResponseCookie.from(authProps.cookieName(), value)
            .httpOnly(true)
            .secure(authProps.cookieSecure())
            .sameSite("Lax")
            .maxAge(Duration.ofSeconds(maxAgeSeconds))
            .path("/")
            .build();
        response.addHeader("Set-Cookie", cookie.toString());
    }

    private PFLMeResponse toMeResponse(PFLUserDAO u) {
        return PFLMeResponse.builder()
            .id(u.getId())
            .name(u.getName())
            .email(u.getEmail())
            .company(u.getCompany())
            .phone(u.getPhone())
            .street(u.getStreet())
            .city(u.getCity())
            .zip(u.getZip())
            .countryCode(u.getCountryCode())
            .country(u.getCountry())
            .deliveryName(u.getDeliveryName())
            .deliveryStreet(u.getDeliveryStreet())
            .deliveryCity(u.getDeliveryCity())
            .deliveryZip(u.getDeliveryZip())
            .deliveryCountryCode(u.getDeliveryCountryCode())
            .deliveryCountry(u.getDeliveryCountry())
            .build();
    }
}
