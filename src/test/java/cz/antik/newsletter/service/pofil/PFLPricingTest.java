package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PFLPricingTest {

    @Test
    void eurFromCzk_rate27_roundsUpToWholeCents() {
        assertThat(PFLPricing.eurFromCzkDouble(54, 27)).isEqualTo(2.00);
        assertThat(PFLPricing.eurFromCzkDouble(27, 27)).isEqualTo(1.00);
        assertThat(PFLPricing.eurFromCzkDouble(108, 27)).isEqualTo(4.00);
        assertThat(PFLPricing.eurFromCzkDouble(81, 27)).isEqualTo(3.00);
        assertThat(PFLPricing.eurFromCzkDouble(55, 27)).isEqualTo(2.04);
        assertThat(PFLPricing.eurFromCzkDouble(110, 27)).isEqualTo(4.08);
        assertThat(PFLPricing.eurFromCzkDouble(1, 27)).isEqualTo(0.04);
        assertThat(PFLPricing.eurFromCzkDouble(0, 27)).isEqualTo(0.0);
        assertThat(PFLPricing.eurFromCzk(55, 27)).hasToString("2.04");
        assertThat(PFLPricing.eurFromCzk(54, 27)).hasToString("2.00");
    }

    @Test
    void eurFromCzk_rate25() {
        assertThat(PFLPricing.eurFromCzkDouble(54, 25)).isEqualTo(2.16);
    }

    @Test
    void eurFromCzk_customerRate24_55czkIs2_30() {
        assertThat(PFLPricing.eurFromCzkDouble(55, 24)).isEqualTo(2.30); // 2,2916… → 2,30
        assertThat(PFLPricing.eurFromCzk(55, 24)).hasToString("2.30");
        assertThat(PFLPricing.eurFromCzkDouble(48, 24)).isEqualTo(2.00);
    }

    @Test
    void eurFromCzk_invalidRate_usesCustomerDefault24() {
        assertThat(PFLPricing.eurFromCzkDouble(54, 0)).isEqualTo(2.25);
        assertThat(PFLPricing.eurFromCzkDouble(55, -1)).isEqualTo(2.30);
    }

    @Test
    void czkFromEur_invalidRate_usesInternalDefault27() {
        assertThat(PFLPricing.czkFromEur(2.0, 0)).isEqualTo(54L);
    }

    @Test
    void effectiveCzk_missingPriceCzk_usesInternalRate() {
        assertThat(PFLPricing.effectiveCzk(null, 2.0, 27.0, "t")).isEqualTo(54L);
        assertThat(PFLPricing.effectiveCzk(55L, 2.0, 27.0, "t")).isEqualTo(55L);
    }

    @Test
    void eurFromCzk_exhaustive1to10000_rate27() {
        for (long czk = 1; czk <= 10_000; czk++) {
            long cents = (czk * 100 + 26) / 27; // ceil(czk * 100 / 27)
            assertThat(PFLPricing.eurFromCzk(czk, 27).movePointRight(2).longValueExact())
                .as("czk=%d", czk).isEqualTo(cents);
        }
    }

    @Test
    void eurSum_inBigDecimal_hasNoFloatingPointNoise() {
        // 55 Kč + 110 Kč při kurzu 27: 2.04 + 4.08 = 6.12
        double sum = PFLPricing.eurFromCzk(55, 27).add(PFLPricing.eurFromCzk(110, 27)).doubleValue();
        assertThat(Double.toString(sum)).isEqualTo("6.12");
        // 5 Kč + 110 Kč: 0.19 + 4.08 – v double by vyšlo 4.2700000000000005, v BigDecimal přesně 4.27
        assertThat(PFLPricing.eurFromCzkDouble(5, 27) + PFLPricing.eurFromCzkDouble(110, 27)).isNotEqualTo(4.27);
        double sum2 = PFLPricing.eurFromCzk(5, 27).add(PFLPricing.eurFromCzk(110, 27)).doubleValue();
        assertThat(Double.toString(sum2)).isEqualTo("4.27");
    }

    @Test
    void eurFromCzk_scaleIsRoundingScale() {
        assertThat(PFLPricing.eurFromCzk(55, 27).scale()).isEqualTo(PFLPricing.EUR_ROUNDING_SCALE);
    }

    @Test
    void czkFromEur_halfUp() {
        assertThat(PFLPricing.czkFromEur(2.0, 27)).isEqualTo(54L);
        assertThat(PFLPricing.czkFromEur(4.5, 27)).isEqualTo(122L); // 121,5 → 122
        assertThat(PFLPricing.czkFromEur(2.2, 27)).isEqualTo(59L);  // 59,4 → 59
    }

    @Test
    void discountedCzk() {
        assertThat(PFLPricing.discountedCzk(55, 50, true)).isEqualTo(28L);
        assertThat(PFLPricing.discountedCzk(54, 50, true)).isEqualTo(27L);
        assertThat(PFLPricing.discountedCzk(55, 50, false)).isEqualTo(55L);
        assertThat(PFLPricing.discountedCzk(55, 0, true)).isEqualTo(55L);
        assertThat(PFLPricing.discountedCzk(55, null, true)).isEqualTo(55L);
    }

    @Test
    void effectiveCzk_prefersPriceCzk_elseFallback() {
        assertThat(PFLPricing.effectiveCzk(55L, 9.99, 27, 1)).isEqualTo(55L);
        assertThat(PFLPricing.effectiveCzk(null, 2.0, 27, 2)).isEqualTo(54L);
        assertThat(PFLPricing.effectiveCzk(null, null, 27, 3)).isEqualTo(0L);
    }
}
