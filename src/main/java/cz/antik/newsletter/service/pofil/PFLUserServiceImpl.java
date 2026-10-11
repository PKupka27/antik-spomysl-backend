package cz.antik.newsletter.service.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import cz.antik.newsletter.configuration.AppEmailProperties;
import cz.antik.newsletter.configuration.AppPofilProperties;
import cz.antik.newsletter.model.pofil.dao.PFLUserDAO;
import cz.antik.newsletter.model.pofil.dto.PFLUserDTO;
import cz.antik.newsletter.model.pofil.dto.PFLUserPageDTO;
import cz.antik.newsletter.repository.pofil.PFLUserRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PFLUserServiceImpl implements PFLUserService {

    private static final Logger logger = LoggerFactory.getLogger(PFLUserServiceImpl.class);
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

    private final PFLUserRepository repository;
    private final MongoTemplate mongoTemplate;
    private final JavaMailSender emailSender;
    private final AppEmailProperties appEmailProperties;
    private final AppPofilProperties appPofilProperties;

    @Override
    public PFLUserPageDTO getUsers(int page, int size, String query) {
        Query q = new Query();

        if (query != null && !query.isBlank()) {
            Pattern pattern = Pattern.compile(Pattern.quote(query.trim()), Pattern.CASE_INSENSITIVE);
            q.addCriteria(new Criteria().orOperator(
                Criteria.where("name").regex(pattern),
                Criteria.where("email").regex(pattern),
                Criteria.where("company").regex(pattern),
                Criteria.where("city").regex(pattern)
            ));
        }

        long total = mongoTemplate.count(q, PFLUserDAO.class);

        q.with(Sort.by(Sort.Direction.DESC, "userId"));
        q.with(PageRequest.of(page, size));

        List<PFLUserDTO> items = mongoTemplate.find(q, PFLUserDAO.class).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());

        return PFLUserPageDTO.builder().items(items).total(total).build();
    }

    @Override
    public Optional<PFLUserDTO> getById(int userId) {
        return repository.findById(userId).map(this::toDTO);
    }

    @Override
    public int deactivateAllUsers() {
        var result = mongoTemplate.updateMulti(
            new Query(),
            new Update().unset("activatedAt"),
            PFLUserDAO.class
        );
        logger.info("Deactivated {} pofil users", result.getModifiedCount());
        return (int) result.getModifiedCount();
    }

    @Override
    public int sendConfirmationEmails() {
        List<PFLUserDAO> eligibleUsers = mongoTemplate.find(
            new Query(Criteria.where("loginCount").gte(1)),
            PFLUserDAO.class
        );

        int sent = 0;
        for (PFLUserDAO user : eligibleUsers) {
            if (user.getEmail() == null || user.getEmail().isBlank()) continue;
            try {
                String token = UUID.randomUUID().toString();
                user.setConfirmationToken(token);
                repository.save(user);

                String link = appPofilProperties.webUrl() + "/confirm-registration?token=" + token;
                String body = EMAIL_TEMPLATE.replace("{LINK}", link);

                MimeMessage message = emailSender.createMimeMessage();
                message.setFrom(appEmailProperties.sendReservationsFrom());
                message.setRecipients(MimeMessage.RecipientType.TO, user.getEmail());
                message.setSubject(CONFIRMATION_SUBJECT);
                message.setContent(body, CONTENT_TYPE);
                emailSender.send(message);
                sent++;
                logger.info("Confirmation email sent to {}", user.getEmail());
            } catch (Exception e) {
                logger.error("Failed to send confirmation to {}: {}", user.getEmail(), e.getMessage());
            }
        }
        logger.info("Sent {} confirmation emails total", sent);
        return sent;
    }

    @Override
    public boolean confirmUser(String token) {
        return repository.findByConfirmationToken(token).map(user -> {
            String now = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                .withZone(ZoneId.of("Europe/Prague"))
                .format(Instant.now());
            user.setActivatedAt(now);
            user.setConfirmationToken(null);
            repository.save(user);
            logger.info("User {} confirmed registration", user.getEmail());
            return true;
        }).orElse(false);
    }

    private PFLUserDTO toDTO(PFLUserDAO dao) {
        return PFLUserDTO.builder()
            .id(dao.getId())
            .userId(dao.getUserId())
            .name(dao.getName())
            .company(dao.getCompany())
            .street(dao.getStreet())
            .city(dao.getCity())
            .zip(dao.getZip())
            .countryCode(dao.getCountryCode())
            .country(dao.getCountry())
            .language(dao.getLanguage())
            .currency(dao.getCurrency())
            .deliveryName(dao.getDeliveryName())
            .deliveryStreet(dao.getDeliveryStreet())
            .deliveryCity(dao.getDeliveryCity())
            .deliveryZip(dao.getDeliveryZip())
            .deliveryCountryCode(dao.getDeliveryCountryCode())
            .deliveryCountry(dao.getDeliveryCountry())
            .email(dao.getEmail())
            .registeredAt(dao.getRegisteredAt())
            .activatedAt(dao.getActivatedAt())
            .lastLoginAt(dao.getLastLoginAt())
            .loginCount(dao.getLoginCount())
            .discount(dao.getDiscount())
            .build();
    }
}
