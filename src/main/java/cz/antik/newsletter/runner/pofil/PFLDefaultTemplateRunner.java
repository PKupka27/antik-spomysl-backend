package cz.antik.newsletter.runner.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

import cz.antik.newsletter.model.pofil.dao.PFLEmailTemplateDAO;
import cz.antik.newsletter.repository.pofil.PFLEmailTemplateRepository;
import lombok.RequiredArgsConstructor;

/**
 * On every startup, inserts mandatory DEFAULT email templates that must always exist.
 * Existing templates are NEVER overwritten — only missing ones are created.
 */
@Component
@RequiredArgsConstructor
public class PFLDefaultTemplateRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PFLDefaultTemplateRunner.class);

    private final PFLEmailTemplateRepository repository;

    public static final String TMPL_READY_FOR_PICKUP = "manual_ready_for_pickup";
    public static final String READY_FOR_PICKUP_SUBJECT =
        "Objednávka ##CISLOOBJEDNAVKY## je připravena k osobnímu odběru – pofil.cz";
    /** Adresa a otevírací doba: antik-spomysl.cz / antik-dily.cz (stav 18. 10. 2026). */
    public static final String READY_FOR_PICKUP_BODY =
        "Dobrý den,\n\n"
        + "Vaše objednávka ##CISLOOBJEDNAVKY## je připravena k osobnímu odběru.\n\n"
        + "Místo odběru: Antik Spomyšl – stará prodejna, Spomyšl čp. 147, 277 05 Spomyšl\n"
        + "Otevírací doba: Po–Pá 9:00–17:00, So 13:00–17:00, Ne zavřeno\n\n"
        + "Při převzetí prosím uveďte číslo objednávky. Pokud se nemůžete dostavit v otevírací době, "
        + "odpovězte na tento e-mail a domluvíme jiný termín.\n\n"
        + "Děkujeme,\npofil.cz";

    @Override
    public void run(ApplicationArguments args) {
        insertIfAbsent(
            "shop_new_order",
            "DEFAULT",
            "Nová objednávka ##CISLOOBJEDNAVKY## – pofil.cz",
            "Dobrý den,\n\nnová objednávka ##CISLOOBJEDNAVKY## od ##JMENO## čeká na zpracování.\n\nCelková částka: ##CASTKA##\nDoprava: ##DOPRAVA##\nPlatba: ##PLATBA##",
            List.of("CISLOOBJEDNAVKY", "JMENO", "CASTKA", "DOPRAVA", "PLATBA")
        );
        insertIfAbsent(
            TMPL_READY_FOR_PICKUP,
            "MANUAL",
            READY_FOR_PICKUP_SUBJECT,
            READY_FOR_PICKUP_BODY,
            List.of("CISLOOBJEDNAVKY", "JMENO")
        );
    }

    private void insertIfAbsent(String key, String type, String subject, String body, List<String> variables) {
        if (repository.findByKey(key).isPresent()) {
            return;
        }
        long now = Instant.now().getEpochSecond();
        repository.save(PFLEmailTemplateDAO.builder()
            .key(key)
            .type(type)
            .label(subject)
            .subject(subject)
            .body(body)
            .variables(variables)
            .active(true)
            .createdAt(now)
            .updatedAt(now)
            .build());
        log.info("PFL default template inserted: {}", key);
    }
}
