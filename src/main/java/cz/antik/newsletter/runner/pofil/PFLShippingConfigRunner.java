package cz.antik.newsletter.runner.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.pofil.dao.PFLShippingConfigDAO;
import cz.antik.newsletter.model.pofil.dao.PFLShippingCountryEntry;
import cz.antik.newsletter.repository.pofil.PFLShippingConfigRepository;
import lombok.RequiredArgsConstructor;

/**
 * On every startup, creates the default shipping configuration document if it does not yet exist.
 * An existing document is NEVER overwritten (admin edits via PUT /pofil/shipping/config are preserved).
 *
 * <p>Default rates v Kč (hlavní, ratesCzk): method 2 = 59 Kč, method 3 (insured letter) = 119 Kč;
 * legacy EUR rates: 2 = 2.2, 3 = 4.4. Method 1 (personal pickup) is always available at 0 Kč
 * and is NOT stored in the rates maps.
 */
@Component
@RequiredArgsConstructor
public class PFLShippingConfigRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PFLShippingConfigRunner.class);
    static final String CONFIG_ID = "default";

    private final PFLShippingConfigRepository repository;

    @Override
    public void run(ApplicationArguments args) {
        if (repository.existsById(CONFIG_ID)) {
            return;
        }

        Map<String, Double> defaultRates = Map.of("2", 2.2, "3", 4.4);
        Map<String, Long> defaultRatesCzk = Map.of("2", 59L, "3", 119L);

        List<PFLShippingCountryEntry> countries = new ArrayList<>();
        countries.add(country("CZ", "Česká republika",   0, defaultRates, defaultRatesCzk));
        countries.add(country("SK", "Slovensko",          1, defaultRates, defaultRatesCzk));
        countries.add(country("DE", "Německo",            2, defaultRates, defaultRatesCzk));
        countries.add(country("AT", "Rakousko",           3, defaultRates, defaultRatesCzk));
        countries.add(country("PL", "Polsko",             4, defaultRates, defaultRatesCzk));
        countries.add(country("HU", "Maďarsko",           5, defaultRates, defaultRatesCzk));

        PFLShippingConfigDAO config = PFLShippingConfigDAO.builder()
            .id(CONFIG_ID)
            .countries(countries)
            .updatedAt(Instant.now().getEpochSecond())
            .updatedBy("system")
            .build();

        repository.save(config);
        log.info("PFL shipping config seeded with {} countries", countries.size());
    }

    private static PFLShippingCountryEntry country(String code, String name, int sortOrder,
                                                    Map<String, Double> rates, Map<String, Long> ratesCzk) {
        return PFLShippingCountryEntry.builder()
            .code(code)
            .name(name)
            .enabled(true)
            .sortOrder(sortOrder)
            .rates(new LinkedHashMap<>(rates))
            .ratesCzk(new LinkedHashMap<>(ratesCzk))
            .build();
    }
}
