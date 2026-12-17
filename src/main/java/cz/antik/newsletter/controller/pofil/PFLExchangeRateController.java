package cz.antik.newsletter.controller.pofil;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<Map<String, Object>> getExchangeRates(HttpServletRequest request) {
        // Kurz se mění ručně v adminu; po uložení se na CDN projeví do 10 min.
        return ResponseEntity.ok()
            .cacheControl(PFLCacheHeaders.publicCache(request, PFLCacheHeaders.CONFIG_BROWSER, PFLCacheHeaders.CONFIG_CDN))
            .body(toBody(exchangeRateService.current()));
    }

    @PutMapping
    public Map<String, Object> saveExchangeRates(@RequestBody Map<String, Double> rates) {
        return toBody(exchangeRateService.save(rates.get("eurCzk"), rates.get("eurUsd"), rates.get("eurCzkCustomer")));
    }

    private static Map<String, Object> toBody(PFLExchangeRateService.Rates r) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("eurCzk", r.eurCzk());
        body.put("eurUsd", r.eurUsd());
        body.put("eurCzkCustomer", r.eurCzkCustomer());
        body.put("eurCzkDefault", r.eurCzkDefault());
        body.put("eurUsdDefault", r.eurUsdDefault());
        body.put("eurCzkCustomerDefault", r.eurCzkCustomerDefault());
        return body;
    }
}
