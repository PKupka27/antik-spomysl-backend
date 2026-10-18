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

    @Override
    public void run(ApplicationArguments args) {
        insertIfAbsent(
            "shop_new_order",
            "DEFAULT",
            "Nová objednávka ##CISLOOBJEDNAVKY## – pofil.cz",
            "Dobrý den,\n\nnová objednávka ##CISLOOBJEDNAVKY## od ##JMENO## čeká na zpracování.\n\nCelková částka: ##CASTKA##\nDoprava: ##DOPRAVA##\nPlatba: ##PLATBA##",
            List.of("CISLOOBJEDNAVKY", "JMENO", "CASTKA", "DOPRAVA", "PLATBA")
        );
        // TODO(Petr): doplnit adresu a otevírací dobu pro osobní odběr (text lze upravit v adminu šablon)
        insertIfAbsent(
            "manual_ready_for_pickup",
            "MANUAL",
            "Objednávka ##CISLOOBJEDNAVKY## je připravena k osobnímu odběru – pofil.cz",
            "Dobrý den,\n\nVaše objednávka ##CISLOOBJEDNAVKY## je připravena k osobnímu odběru.\n"
                + "Termín vyzvednutí si prosím domluvte odpovědí na tento e-mail.\n\nDěkujeme,\npofil.cz",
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
