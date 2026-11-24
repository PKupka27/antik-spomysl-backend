package cz.antik.newsletter.controller.pofil;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.service.pofil.PFLExchangeRateService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/exchange-rates")
@RequiredArgsConstructor
public class PFLExchangeRateController {

    private final PFLExchangeRateService exchangeRateService;

    @GetMapping
    public Map<String, Object> getExchangeRates() {
        return toBody(exchangeRateService.current());
    }

    @PutMapping
    public Map<String, Object> saveExchangeRates(@RequestBody Map<String, Double> rates) {
        return toBody(exchangeRateService.save(rates.get("eurCzk"), rates.get("eurUsd")));
    }

    private static Map<String, Object> toBody(PFLExchangeRateService.Rates r) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("eurCzk", r.eurCzk());
        body.put("eurUsd", r.eurUsd());
        body.put("eurCzkDefault", r.eurCzkDefault());
        body.put("eurUsdDefault", r.eurUsdDefault());
        return body;
    }
}
