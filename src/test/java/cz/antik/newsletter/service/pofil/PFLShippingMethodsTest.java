package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.Test;

import java.util.Map;

import cz.antik.newsletter.model.pofil.dao.PFLShippingCountryEntry;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;

import static org.assertj.core.api.Assertions.assertThat;

class PFLShippingMethodsTest {

    @Test
    void isAllowedForCountry() {
        assertThat(PFLShippingMethods.isAllowedForCountry(3, "CZ")).isTrue();
        assertThat(PFLShippingMethods.isAllowedForCountry(3, "SK")).isFalse();
        assertThat(PFLShippingMethods.isAllowedForCountry(5, "DE")).isTrue();
        assertThat(PFLShippingMethods.isAllowedForCountry(1, "DE")).isTrue();
        assertThat(PFLShippingMethods.isAllowedForCountry(2, "DE")).isTrue();
    }

    @Test
    void isKnown() {
        assertThat(PFLShippingMethods.isKnown(1)).isTrue();
        assertThat(PFLShippingMethods.isKnown(5)).isTrue();
        assertThat(PFLShippingMethods.isKnown(4)).isFalse(); // Balíkovna: reserved
        assertThat(PFLShippingMethods.isKnown(null)).isFalse();
    }

    @Test
    void names() {
        assertThat(PFLShippingMethods.NAMES.get(3)).isEqualTo("Cenné psaní");
        assertThat(PFLShippingMethods.NAMES.get(5)).isEqualTo("Doporučené psaní");
    }

    @Test
    void buildMethods_skipsUnknownAndDomesticOnlyAbroad() {
        PFLShippingCountryEntry de = PFLShippingCountryEntry.builder()
            .code("DE").name("Německo").enabled(true)
            .rates(Map.of("2", 10.0, "3", 20.0, "5", 12.0, "7", 1.0)).build();
        assertThat(PFLShippingMethods.buildMethods(de, 27.0, 27.0))
            .extracting(PFLShippingOptionDTO::getId).containsExactly(1, 2, 5);
    }

    @Test
    void buildMethods_nullCountry_onlyPickup() {
        assertThat(PFLShippingMethods.buildMethods(null, 27.0, 27.0))
            .extracting(PFLShippingOptionDTO::getId).containsExactly(1);
    }

    private static PFLShippingOptionDTO method(java.util.List<PFLShippingOptionDTO> list, int id) {
        return list.stream().filter(m -> m.getId() == id).findFirst().orElseThrow();
    }

    @Test
    void buildMethods_ratesCzkOnly_costIsEurRoundedUpToCents() {
        PFLShippingCountryEntry cz = PFLShippingCountryEntry.builder()
            .code("CZ").name("Česká republika").enabled(true)
            .ratesCzk(Map.of("2", 59L, "3", 110L)).build();
        var methods = PFLShippingMethods.buildMethods(cz, 27.0, 27.0);
        assertThat(methods).extracting(PFLShippingOptionDTO::getId).containsExactly(1, 2, 3);
        assertThat(method(methods, 1).getCostCzk()).isZero();
        assertThat(method(methods, 1).getCost()).isZero();
        assertThat(method(methods, 2).getCostCzk()).isEqualTo(59L);
        assertThat(method(methods, 2).getCost()).isEqualTo(2.19);
        assertThat(method(methods, 3).getCostCzk()).isEqualTo(110L);
        assertThat(method(methods, 3).getCost()).isEqualTo(4.08);
    }

    @Test
    void buildMethods_legacyRatesOnly_fallbackRoundEurTimesRate() {
        PFLShippingCountryEntry cz = PFLShippingCountryEntry.builder()
            .code("CZ").name("Česká republika").enabled(true)
            .rates(Map.of("2", 4.0, "3", 6.0)).build();
        var methods = PFLShippingMethods.buildMethods(cz, 27.0, 27.0);
        assertThat(method(methods, 2).getCostCzk()).isEqualTo(108L);
        assertThat(method(methods, 2).getCost()).isEqualTo(4.0);
        assertThat(method(methods, 3).getCostCzk()).isEqualTo(162L);
        assertThat(method(methods, 3).getCost()).isEqualTo(6.0);
    }

    @Test
    void buildMethods_both_ratesCzkWins_unionOfKeys() {
        PFLShippingCountryEntry de = PFLShippingCountryEntry.builder()
            .code("DE").name("Německo").enabled(true)
            .rates(Map.of("2", 10.0, "5", 20.0))
            .ratesCzk(Map.of("2", 280L)).build();
        var methods = PFLShippingMethods.buildMethods(de, 27.0, 27.0);
        assertThat(methods).extracting(PFLShippingOptionDTO::getId).containsExactly(1, 2, 5);
        assertThat(method(methods, 2).getCostCzk()).isEqualTo(280L);
        assertThat(method(methods, 2).getCost()).isEqualTo(10.38); // 280/27 = 10,370… → 10,38
        assertThat(method(methods, 5).getCostCzk()).isEqualTo(540L);
        assertThat(method(methods, 5).getCost()).isEqualTo(20.0);
    }
}
