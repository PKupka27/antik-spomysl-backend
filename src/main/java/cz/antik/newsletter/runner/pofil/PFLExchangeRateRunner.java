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
 * Při startu uloží pofilový kurz {@code EUR_CZK} = 27, jen když v configurationDAO chybí.
 * Existující hodnotu NIKDY nepřepisuje (admin ji mění přes PUT /pofil/exchange-rates). EUR_USD neřeší.
 * <p>ConfigurationService je sdílená s Antikem – runner ji jen volá.
 */
@Component
@RequiredArgsConstructor
public class PFLExchangeRateRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PFLExchangeRateRunner.class);
    static final String DEFAULT_EUR_CZK = "27";

    private final ConfigurationService configurationService;
    private final PFLExchangeRateService exchangeRateService;

    @Override
    public void run(ApplicationArguments args) {
        if (configurationService.findByKey(PFLExchangeRateService.EUR_CZK_KEY) != null) {
            return;
        }
        configurationService.saveConfiguration(
            new ConfigurationDTO(null, PFLExchangeRateService.EUR_CZK_KEY, DEFAULT_EUR_CZK));
        exchangeRateService.invalidate();
        log.info("PFL kurz {} chyběl, uložena výchozí hodnota {}", PFLExchangeRateService.EUR_CZK_KEY, DEFAULT_EUR_CZK);
    }
}
