package cz.antik.newsletter.controller.pofil;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.dao.PFLShippingConfigDAO;
import cz.antik.newsletter.model.pofil.dao.PFLShippingCountryEntry;
import cz.antik.newsletter.model.pofil.dto.PFLShippingCountryDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;
import cz.antik.newsletter.repository.pofil.PFLShippingConfigRepository;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/shipping")
@RequiredArgsConstructor
public class PFLShippingController {

    /** Names of shipping methods; must stay in sync with PFLOrderServiceImpl.SHIPPING_METHODS. */
    static final Map<Integer, String> SHIPPING_METHODS = Map.of(
        1, "Osobní odběr",
        2, "Obyčejné psaní bez pojištění",
        3, "Cenné psaní (doporučeně)"
    );

    private final PFLShippingConfigRepository configRepository;

    /**
     * Public endpoint: returns all enabled countries sorted by sortOrder.
     * Each country includes method 1 (personal pickup, 0 EUR) plus its configured rates.
     */
    @GetMapping("/countries")
    public ResponseEntity<List<PFLShippingCountryDTO>> getCountries() {
        PFLShippingConfigDAO config = configRepository.findById("default")
            .orElse(PFLShippingConfigDAO.builder().countries(List.of()).build());

        List<PFLShippingCountryDTO> result = Optional.ofNullable(config.getCountries())
            .orElse(List.of()).stream()
            .filter(c -> Boolean.TRUE.equals(c.getEnabled()))
            .sorted(Comparator.comparingInt(c -> Optional.ofNullable(c.getSortOrder()).orElse(999)))
            .map(c -> PFLShippingCountryDTO.builder()
                .code(c.getCode())
                .name(c.getName())
                .methods(buildMethods(c))
                .build())
            .collect(Collectors.toList());

        return ResponseEntity.ok(result);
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
     * Validates unique country codes; sets updatedAt/updatedBy before saving.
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
        }
        request.setId("default");
        request.setUpdatedAt(Instant.now().getEpochSecond());
        request.setUpdatedBy(authentication != null ? authentication.getName() : "unknown");
        return ResponseEntity.ok(configRepository.save(request));
    }

    private List<PFLShippingOptionDTO> buildMethods(PFLShippingCountryEntry country) {
        List<PFLShippingOptionDTO> methods = new ArrayList<>();
        methods.add(PFLShippingOptionDTO.builder()
            .id(1)
            .name(SHIPPING_METHODS.get(1))
            .cost(0.0)
            .build());
        if (country.getRates() != null) {
            country.getRates().forEach((idStr, cost) -> {
                try {
                    int id = Integer.parseInt(idStr);
                    String name = SHIPPING_METHODS.get(id);
                    if (name != null) {
                        methods.add(PFLShippingOptionDTO.builder()
                            .id(id)
                            .name(name)
                            .cost(cost)
                            .build());
                    }
                } catch (NumberFormatException ignored) {
                    // skip invalid method id keys
                }
            });
        }
        methods.sort(Comparator.comparingInt(PFLShippingOptionDTO::getId));
        return methods;
    }
}
