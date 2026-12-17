package cz.antik.newsletter.controller.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dao.PFLShippingConfigDAO;
import cz.antik.newsletter.model.pofil.dao.PFLShippingCountryEntry;
import cz.antik.newsletter.model.pofil.dto.PFLShippingCountryDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;
import cz.antik.newsletter.repository.pofil.PFLShippingConfigRepository;
import cz.antik.newsletter.service.pofil.PFLExchangeRateService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PFLShippingControllerTest {

    @Mock PFLShippingConfigRepository configRepository;
    @Mock PFLExchangeRateService exchangeRateService;

    @InjectMocks PFLShippingController controller;

    @BeforeEach
    void rate27() {
        lenient().when(exchangeRateService.current()).thenReturn(new PFLExchangeRateService.Rates(27.0, 1.30, 27.0, false, false, false));
    }

    private static PFLShippingCountryEntry country(String code, int sortOrder, Map<String, Double> rates) {
        return PFLShippingCountryEntry.builder()
            .code(code).name(code).enabled(true).sortOrder(sortOrder).rates(new HashMap<>(rates)).build();
    }

    private static PFLShippingConfigDAO config(PFLShippingCountryEntry... countries) {
        return PFLShippingConfigDAO.builder().id("default").countries(List.of(countries)).build();
    }

    @Test
    void countries_returnsPickupPlusRates_sortedById_andSkips3Abroad() {
        when(configRepository.findById("default")).thenReturn(Optional.of(config(
            country("CZ", 1, Map.of("5", 5.5, "3", 4.0, "2", 2.0)),
            country("DE", 2, Map.of("2", 10.0, "3", 20.0)),
            country("SK", 3, Map.of("2", 8.0, "5", 9.0))
        )));

        List<PFLShippingCountryDTO> result = controller.getCountries(new org.springframework.mock.web.MockHttpServletRequest()).getBody();

        assertThat(result).extracting(PFLShippingCountryDTO::getCode).containsExactly("CZ", "DE", "SK");
        assertThat(result.get(0).getMethods())
            .extracting(PFLShippingOptionDTO::getId, PFLShippingOptionDTO::getName, PFLShippingOptionDTO::getCost)
            .containsExactly(
                tuple(1, "Osobní odběr", 0.0),
                tuple(2, "Obyčejné psaní bez pojištění", 2.0),   // 54 Kč
                tuple(3, "Cenné psaní", 4.0),                    // 108 Kč
                tuple(5, "Doporučené psaní", 5.52));             // round(148,5) = 149 Kč → 5,52 €
        assertThat(result.get(0).getMethods()).extracting(PFLShippingOptionDTO::getCostCzk)
            .containsExactly(0L, 54L, 108L, 149L);
        // DE: "3" is in rates but domestic-only; no "5" rate → not offered
        assertThat(result.get(1).getMethods()).extracting(PFLShippingOptionDTO::getId).containsExactly(1, 2);
        assertThat(result.get(2).getMethods()).extracting(PFLShippingOptionDTO::getId).containsExactly(1, 2, 5);
    }

    @Test
    void putConfig_unknownMethodKey_throwsIllegalArgument() {
        PFLShippingConfigDAO req = config(country("CZ", 1, Map.of("2", 2.0, "7", 1.0)));

        assertThatThrownBy(() -> controller.updateConfig(req, null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Unknown shipping method id: 7");
        verify(configRepository, never()).save(any());
    }

    @Test
    void putConfig_reservedBalikovnaKey_throwsIllegalArgument() {
        PFLShippingConfigDAO req = config(country("CZ", 1, Map.of("4", 3.0)));

        assertThatThrownBy(() -> controller.updateConfig(req, null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void putConfig_with5_saves() {
        when(configRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        PFLShippingConfigDAO req = config(country("CZ", 1, Map.of("2", 2.0, "3", 4.0, "5", 5.5)));

        PFLShippingConfigDAO saved = controller.updateConfig(req, null).getBody();

        assertThat(saved.getCountries().get(0).getRates()).containsOnly(
            Map.entry("2", 2.0), Map.entry("3", 4.0), Map.entry("5", 5.5));
    }

    @Test
    void putConfig_foreign3_silentlyRemoved_CZ3_kept() {
        ArgumentCaptor<PFLShippingConfigDAO> captor = ArgumentCaptor.forClass(PFLShippingConfigDAO.class);
        when(configRepository.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));
        PFLShippingConfigDAO req = config(
            country("CZ", 1, Map.of("2", 2.0, "3", 4.0)),
            country("DE", 2, Map.of("2", 10.0, "3", 20.0, "5", 12.0)));

        PFLShippingConfigDAO returned = controller.updateConfig(req, null).getBody();

        PFLShippingConfigDAO saved = captor.getValue();
        assertThat(saved.getCountries().get(0).getRates()).containsOnly(
            Map.entry("2", 2.0), Map.entry("3", 4.0));
        assertThat(saved.getCountries().get(1).getRates()).containsOnly(
            Map.entry("2", 10.0), Map.entry("5", 12.0));
        assertThat(returned.getCountries().get(1).getRates()).doesNotContainKey("3");
    }

    // ─── ratesCzk (hlavní) ───────────────────────────────────────────────────

    @Test
    void putConfig_onlyEurRates_derivesRatesCzk() {
        when(configRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        PFLShippingConfigDAO req = config(country("CZ", 1, Map.of("2", 4.0, "3", 6.0)));

        PFLShippingConfigDAO saved = controller.updateConfig(req, null).getBody();

        assertThat(saved.getCountries().get(0).getRatesCzk()).containsOnly(
            Map.entry("2", 108L), Map.entry("3", 162L));
        assertThat(saved.getCountries().get(0).getRates()).containsOnly(
            Map.entry("2", 4.0), Map.entry("3", 6.0));
    }

    @Test
    void putConfig_ratesCzk_derivesEurCentRates_andSanitizes() {
        when(configRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Map<String, Long> czk = new HashMap<>();
        czk.put("2", 59L);
        czk.put("3", 119L);  // domestic-only → v DE zahodit
        czk.put("5", null);  // null → zahodit
        PFLShippingCountryEntry de = PFLShippingCountryEntry.builder()
            .code("DE").name("DE").enabled(true).sortOrder(1)
            .rates(new HashMap<>(Map.of("2", 1.0))).ratesCzk(czk).build();

        PFLShippingConfigDAO saved = controller.updateConfig(config(de), null).getBody();

        assertThat(saved.getCountries().get(0).getRatesCzk()).containsOnly(Map.entry("2", 59L));
        assertThat(saved.getCountries().get(0).getRates()).containsOnly(Map.entry("2", 2.19)); // 59/27 = 2,185… → 2,19
    }

    @Test
    void putConfig_ratesCzkUnknownKey_throws() {
        PFLShippingCountryEntry cz = PFLShippingCountryEntry.builder()
            .code("CZ").name("CZ").enabled(true).ratesCzk(new HashMap<>(Map.of("7", 10L))).build();

        assertThatThrownBy(() -> controller.updateConfig(config(cz), null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Unknown shipping method id: 7");
        verify(configRepository, never()).save(any());
    }
}
