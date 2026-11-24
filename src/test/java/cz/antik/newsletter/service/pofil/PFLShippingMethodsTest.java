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
        assertThat(PFLShippingMethods.buildMethods(de))
            .extracting(PFLShippingOptionDTO::getId).containsExactly(1, 2, 5);
    }

    @Test
    void buildMethods_nullCountry_onlyPickup() {
        assertThat(PFLShippingMethods.buildMethods(null))
            .extracting(PFLShippingOptionDTO::getId).containsExactly(1);
    }
}
