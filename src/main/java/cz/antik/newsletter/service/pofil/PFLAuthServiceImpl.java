package cz.antik.newsletter.service.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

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
import cz.antik.newsletter.repository.pofil.PFLUserRepository;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PFLAuthServiceImpl implements PFLAuthService {

    private static final Logger log = LoggerFactory.getLogger(PFLAuthServiceImpl.class);
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter
        .ofPattern("yyyy-MM-dd HH:mm:ss")
        .withZone(ZoneId.of("Europe/Prague"));

    private static final String RESET_SUBJECT = "Resetování hesla — pofil.cz";
    private static final String RESET_TEMPLATE = """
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

    @Override
    public PFLMeResponse login(String email, String rawPassword, HttpServletResponse response) {
        PFLUserDAO user = userRepository.findByEmail(email)
            .orElseThrow(() -> new PFLAuthException("Nesprávný e-mail nebo heslo."));

        if (user.getPassword() == null || user.getPassword().isBlank()) {
            // Account has no password — imported user who never set one
            throw new PFLAuthException("Tento ucet nema nastavene heslo. Pouzijte funkci resetovani hesla.");
        }

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new PFLAuthException("Nesprávný e-mail nebo heslo.");
        }

        // Update login stats (best-effort, do not fail login on error)
        try {
            String now = DT_FMT.format(Instant.now());
            user.setLastLoginAt(now);
            user.setLoginCount(user.getLoginCount() == null ? 1 : user.getLoginCount() + 1);
            userRepository.save(user);
        } catch (Exception e) {
            log.warn("Failed to update lastLoginAt for user {}: {}", user.getId(), e.getMessage());
        }

        long maxAgeMs = (long) authProps.cookieMaxAgeSeconds() * 1000L;
        String token = jwtUtils.generatePflUserToken(email, maxAgeMs);
        addAuthCookie(response, token, authProps.cookieMaxAgeSeconds());

        log.info("Pofil user {} logged in", user.getId());
        return toMeResponse(user);
    }

    @Override
    public void logout(HttpServletResponse response) {
        addAuthCookie(response, "", 0);
    }

    @Override
    public PFLMeResponse me(String email) {
        PFLUserDAO user = userRepository.findByEmail(email)
            .orElseThrow(() -> new PFLAuthException("Uživatel nenalezen."));
        return toMeResponse(user);
    }

    @Override
    public void forgotPassword(String email) {
        // Always respond the same way — do not reveal whether the email exists.
        userRepository.findByEmail(email).ifPresent(user -> {
            String token = UUID.randomUUID().toString();
            long expiresAt = Instant.now().getEpochSecond() + authProps.resetTokenTtlSeconds();
            user.setPasswordResetToken(token);
            user.setPasswordResetExpiresAt(expiresAt);
            userRepository.save(user);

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
        PFLUserDAO user = userRepository.findByPasswordResetToken(token)
            .orElseThrow(() -> new PFLAuthException("Neplatný nebo již použitý odkaz pro resetování hesla."));

        long now = Instant.now().getEpochSecond();
        if (user.getPasswordResetExpiresAt() == null || user.getPasswordResetExpiresAt() < now) {
            throw new PFLAuthException("Odkaz pro resetování hesla vypršel. Požádejte o nový.");
        }

        user.setPassword(passwordEncoder.encode(newRawPassword));
        user.setPasswordResetToken(null);
        user.setPasswordResetExpiresAt(null);
        userRepository.save(user);

        log.info("Password reset completed for user {}", user.getId());
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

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
