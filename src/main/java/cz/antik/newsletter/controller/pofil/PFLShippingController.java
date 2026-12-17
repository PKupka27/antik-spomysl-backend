package cz.antik.newsletter.controller.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.dao.PFLShippingConfigDAO;
import cz.antik.newsletter.model.pofil.dao.PFLShippingCountryEntry;
import cz.antik.newsletter.model.pofil.dto.PFLShippingCountryDTO;
import cz.antik.newsletter.repository.pofil.PFLShippingConfigRepository;
import cz.antik.newsletter.service.pofil.PFLExchangeRateService;
import cz.antik.newsletter.service.pofil.PFLPricing;
import cz.antik.newsletter.service.pofil.PFLShippingMethods;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/shipping")
@RequiredArgsConstructor
public class PFLShippingController {

    private static final Logger log = LoggerFactory.getLogger(PFLShippingController.class);

    private final PFLShippingConfigRepository configRepository;
    private final PFLExchangeRateService exchangeRateService;

    /**
     * Public endpoint: returns all enabled countries sorted by sortOrder.
     * Each country includes method 1 (personal pickup, 0 EUR) plus its configured rates
     * (domestic-only methods are omitted outside CZ).
     */
    @GetMapping("/countries")
    public ResponseEntity<List<PFLShippingCountryDTO>> getCountries(HttpServletRequest request) {
        PFLShippingConfigDAO config = configRepository.findById("default")
            .orElse(PFLShippingConfigDAO.builder().countries(List.of()).build());
        PFLExchangeRateService.Rates rates = exchangeRateService.current();

        List<PFLShippingCountryDTO> result = Optional.ofNullable(config.getCountries())
            .orElse(List.of()).stream()
            .filter(c -> Boolean.TRUE.equals(c.getEnabled()))
            .sorted(Comparator.comparingInt(c -> Optional.ofNullable(c.getSortOrder()).orElse(999)))
            .map(c -> PFLShippingCountryDTO.builder()
                .code(c.getCode())
                .name(c.getName())
                .methods(PFLShippingMethods.buildMethods(c, rates.eurCzkCustomer(), rates.eurCzk()))
                .build())
            .collect(Collectors.toList());

        return ResponseEntity.ok()
            .cacheControl(PFLCacheHeaders.publicCache(request, PFLCacheHeaders.CONFIG_BROWSER, PFLCacheHeaders.CONFIG_CDN))
            .body(result);
    }

    /** Admin endpoint: returns the full shipping configuration document. */
    @GetMapping("/config")
    public ResponseEntity<PFLShippingConfigDAO> getConfig() {
        return configRepository.findById("default")
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Admin endpoint: replaces the shipping configuration.
     * Validates unique country codes and that every rate key is a known postal method;
     * silently drops domestic-only methods (cenné psaní) from non-CZ countries;
     * sets updatedAt/updatedBy before saving.
     */
    @PutMapping("/config")
    public ResponseEntity<PFLShippingConfigDAO> updateConfig(
        @Valid @RequestBody PFLShippingConfigDAO request,
        Authentication authentication
    ) {
        if (request.getCountries() != null) {
            List<String> codes = request.getCountries().stream()
                .map(PFLShippingCountryEntry::getCode)
                .collect(Collectors.toList());
            if (new HashSet<>(codes).size() != codes.size()) {
                throw new IllegalArgumentException("Country codes must be unique");
            }
            PFLExchangeRateService.Rates rates = exchangeRateService.current();
            request.getCountries().forEach(c -> {
                sanitizeRates(c);
                deriveRates(c, rates.eurCzkCustomer(), rates.eurCzk());
            });
        }
        request.setId("default");
        request.setUpdatedAt(Instant.now().getEpochSecond());
        request.setUpdatedBy(authentication != null ? authentication.getName() : "unknown");
        return ResponseEntity.ok(configRepository.save(request));
    }

    private static void sanitizeRates(PFLShippingCountryEntry country) {
        if (country.getRates() != null) {
            country.setRates(sanitize(country.getRates(), country.getCode()));
        }
        if (country.getRatesCzk() != null) {
            country.setRatesCzk(sanitize(country.getRatesCzk(), country.getCode()));
        }
    }

    /** Neznámé id → IllegalArgumentException; domestic-only mimo CZ a null hodnoty se zahodí. */
    private static <T> Map<String, T> sanitize(Map<String, T> rates, String countryCode) {
        Map<String, T> cleaned = new LinkedHashMap<>();
        rates.forEach((key, cost) -> {
            int id;
            try {
                id = Integer.parseInt(key);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Unknown shipping method id: " + key);
            }
            if (!PFLShippingMethods.POSTAL.contains(id)) {
                throw new IllegalArgumentException("Unknown shipping method id: " + key);
            }
            if (!PFLShippingMethods.isAllowedForCountry(id, countryCode)) {
                log.info("Shipping config: removed domestic-only method {} from {}", id, countryCode);
                return;
            }
            if (cost == null) return;
            cleaned.put(key, cost);
        });
        return cleaned;
    }

    /**
     * ratesCzk je hlavní: když ho admin pošle, rates (EUR) = eurFromCzk kurzem pro zákazníky (nahoru na celé centy).
     * Když pošle jen rates (dnešní admin), ratesCzk = round(rates × interní kurz).
     */
    static void deriveRates(PFLShippingCountryEntry country, double customerRate, double internalRate) {
        if (country.getRatesCzk() != null) {
            Map<String, Double> eur = new LinkedHashMap<>();
            country.getRatesCzk().forEach((k, czk) -> eur.put(k, PFLPricing.eurFromCzkDouble(czk, customerRate)));
            country.setRates(eur);
        } else if (country.getRates() != null) {
            Map<String, Long> czk = new LinkedHashMap<>();
            country.getRates().forEach((k, eur) -> czk.put(k, PFLPricing.czkFromEur(eur, internalRate)));
            country.setRatesCzk(czk);
        }
    }
}
