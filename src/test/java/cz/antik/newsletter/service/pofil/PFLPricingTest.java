package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PFLPricingTest {

    @Test
    void eurFromCzk_rate27_roundsUpToWholeEuro() {
        assertThat(PFLPricing.eurFromCzkDouble(54, 27)).isEqualTo(2.0);
        assertThat(PFLPricing.eurFromCzkDouble(27, 27)).isEqualTo(1.0);
        assertThat(PFLPricing.eurFromCzkDouble(108, 27)).isEqualTo(4.0);
        assertThat(PFLPricing.eurFromCzkDouble(81, 27)).isEqualTo(3.0);
        assertThat(PFLPricing.eurFromCzkDouble(55, 27)).isEqualTo(3.0);
        assertThat(PFLPricing.eurFromCzkDouble(1, 27)).isEqualTo(1.0);
        assertThat(PFLPricing.eurFromCzkDouble(0, 27)).isEqualTo(0.0);
    }

    @Test
    void eurFromCzk_rate25() {
        assertThat(PFLPricing.eurFromCzkDouble(54, 25)).isEqualTo(3.0);
    }

    @Test
    void eurFromCzk_invalidRate_usesDefault27() {
        assertThat(PFLPricing.eurFromCzkDouble(54, 0)).isEqualTo(2.0);
        assertThat(PFLPricing.eurFromCzkDouble(55, -1)).isEqualTo(3.0);
    }

    @Test
    void eurFromCzk_exhaustive1to10000_rate27() {
        for (long czk = 1; czk <= 10_000; czk++) {
            long expected = czk % 27 == 0 ? czk / 27 : czk / 27 + 1;
            assertThat(PFLPricing.eurFromCzk(czk, 27).longValueExact()).as("czk=%d", czk).isEqualTo(expected);
        }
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
