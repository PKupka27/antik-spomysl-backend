package cz.antik.newsletter.runner.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import cz.antik.newsletter.model.antik.ConfigurationDTO;
import cz.antik.newsletter.service.antik.ConfigurationService;
import cz.antik.newsletter.service.pofil.PFLExchangeRateService;
import lombok.RequiredArgsConstructor;

/**
 * Při startu uloží pofilové kurzy {@code EUR_CZK} = 27 (interní) a {@code EUR_CZK_CUSTOMER} = 24 (pro zákazníky),
 * každý jen když v configurationDAO chybí. Existující hodnoty NIKDY nepřepisuje
 * (admin je mění přes PUT /pofil/exchange-rates). EUR_USD neřeší.
 * <p>ConfigurationService je sdílená s Antikem – runner ji jen volá.
 */
@Component
@RequiredArgsConstructor
public class PFLExchangeRateRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PFLExchangeRateRunner.class);
    static final String DEFAULT_EUR_CZK = "27";
    static final String DEFAULT_EUR_CZK_CUSTOMER = "24";

    private final ConfigurationService configurationService;
    private final PFLExchangeRateService exchangeRateService;

    @Override
    public void run(ApplicationArguments args) {
        boolean saved = saveIfMissing(PFLExchangeRateService.EUR_CZK_KEY, DEFAULT_EUR_CZK);
        saved |= saveIfMissing(PFLExchangeRateService.EUR_CZK_CUSTOMER_KEY, DEFAULT_EUR_CZK_CUSTOMER);
        if (saved) {
            exchangeRateService.invalidate();
        }
    }

    private boolean saveIfMissing(String key, String value) {
        if (configurationService.findByKey(key) != null) {
            return false;
        }
        configurationService.saveConfiguration(new ConfigurationDTO(null, key, value));
        log.info("PFL kurz {} chyběl, uložena výchozí hodnota {}", key, value);
        return true;
    }
}
