package cz.antik.newsletter.controller.pofil;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.model.antik.ConfigurationDTO;
import cz.antik.newsletter.service.antik.ConfigurationService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/exchange-rates")
@RequiredArgsConstructor
public class PFLExchangeRateController {

    private final ConfigurationService configurationService;

    @GetMapping
    public Map<String, Double> getExchangeRates() {
        return Map.of(
            "eurCzk", parseRate(configurationService.findByKey("EUR_CZK"), 27.0),
            "eurUsd", parseRate(configurationService.findByKey("EUR_USD"), 1.30)
        );
    }

    @PutMapping
    public Map<String, Double> saveExchangeRates(@RequestBody Map<String, Double> rates) {
        if (rates.containsKey("eurCzk")) {
            configurationService.saveConfiguration(
                new ConfigurationDTO(null, "EUR_CZK", String.valueOf(rates.get("eurCzk")))
            );
        }
        if (rates.containsKey("eurUsd")) {
            configurationService.saveConfiguration(
                new ConfigurationDTO(null, "EUR_USD", String.valueOf(rates.get("eurUsd")))
            );
        }
        return getExchangeRates();
    }

    private double parseRate(ConfigurationDTO dto, double defaultValue) {
        if (dto == null || dto.getValue() == null) return defaultValue;
        try {
            return Double.parseDouble(dto.getValue());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
