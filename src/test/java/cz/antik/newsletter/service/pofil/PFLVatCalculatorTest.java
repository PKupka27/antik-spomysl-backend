package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.Test;

import java.util.List;

import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;

import static org.assertj.core.api.Assertions.assertThat;

class PFLVatCalculatorTest {

    private static PFLOrderItemDAO vatItem(int pofilId, double price, int qty) {
        return PFLOrderItemDAO.builder()
            .pofilId(pofilId).price(price).quantity(qty).vatIncluded(true).build();
    }

    private static PFLOrderItemDAO noVatItem(int pofilId, double price, int qty) {
        return PFLOrderItemDAO.builder()
            .pofilId(pofilId).price(price).quantity(qty).vatIncluded(false).build();
    }

    // ─── reference case: 1× obal 3.52 EUR, rate=0.21, kurz=24.5 ─────────────

    @Test
    void oneVatItem_correctCalculation() {
        PFLVatCalculator.Result r = PFLVatCalculator.compute(
            List.of(vatItem(156207, 3.52, 1)), 0.21, 24.5);

        assertThat(r.grossEur()).isEqualTo(3.52);
        assertThat(r.grossCzk()).isEqualTo(86L);  // round(3.52 × 24.5) = round(86.24)
        assertThat(r.vatCzk()).isEqualTo(15L);     // round(86 × 0.21 / 1.21) = round(14.93)
        assertThat(r.baseCzk()).isEqualTo(71L);    // 86 − 15
        assertThat(r.rate()).isEqualTo(0.21);
    }

    // ─── no vatIncluded items → all zeros ─────────────────────────────────────

    @Test
    void noVatIncludedItems_allZeros() {
        PFLVatCalculator.Result r = PFLVatCalculator.compute(
            List.of(noVatItem(1, 10.0, 1), noVatItem(2, 5.0, 2)), 0.21, 24.5);

        assertThat(r.grossEur()).isEqualTo(0.0);
        assertThat(r.vatEur()).isEqualTo(0.0);
        assertThat(r.baseEur()).isEqualTo(0.0);
        assertThat(r.grossCzk()).isEqualTo(0L);
        assertThat(r.vatCzk()).isEqualTo(0L);
        assertThat(r.baseCzk()).isEqualTo(0L);
    }

    @Test
    void emptyItemsList_allZeros() {
        PFLVatCalculator.Result r = PFLVatCalculator.compute(List.of(), 0.21, 24.5);
        assertThat(r.grossCzk()).isEqualTo(0L);
    }

    // ─── qty=3 multiplies amounts ─────────────────────────────────────────────

    @Test
    void vatItemQty3_amountsMultiplied() {
        // 3 × 3.52 EUR = 10.56 EUR, kurz=24.5
        PFLVatCalculator.Result r = PFLVatCalculator.compute(
            List.of(vatItem(156207, 3.52, 3)), 0.21, 24.5);

        assertThat(r.grossEur()).isEqualTo(10.56);
        assertThat(r.grossCzk()).isEqualTo(259L);  // round(10.56 × 24.5) = round(258.72)
        assertThat(r.vatCzk()).isEqualTo(45L);      // round(259 × 0.21 / 1.21)
        assertThat(r.baseCzk()).isEqualTo(214L);    // 259 − 45
    }

    // ─── mixed items (some vatIncluded, some not) ─────────────────────────────

    @Test
    void mixedItems_onlyVatIncludedAggregated() {
        PFLVatCalculator.Result r = PFLVatCalculator.compute(
            List.of(vatItem(156207, 3.52, 1), noVatItem(99, 100.0, 1)), 0.21, 24.5);

        assertThat(r.grossEur()).isEqualTo(3.52); // non-vat item excluded
        assertThat(r.grossCzk()).isEqualTo(86L);
    }

    // ─── mapper fallback: order DAO without vatItemsGross set ─────────────────

    /**
     * Verifies the same algorithm used in PFLOrderMapper.fillVatItemsFallback.
     * When vatItemsGross is null in the DB (legacy order), the mapper computes via
     * PFLVatCalculator.compute — this test validates that computation produces
     * correct results for a legacy order that has a vatIncluded item.
     */
    @Test
    void mapperFallback_legacyOrderWithVatItem_computedCorrectly() {
        // Build a list of items like a legacy order DAO would have
        List<PFLOrderItemDAO> items = List.of(
            vatItem(156207, 3.52, 1),
            noVatItem(42, 15.0, 1));

        double exchangeRate = 24.5;
        PFLVatCalculator.Result r = PFLVatCalculator.compute(items, 0.21, exchangeRate);

        assertThat(r.grossCzk()).isEqualTo(86L);
        assertThat(r.vatCzk()).isEqualTo(15L);
        assertThat(r.baseCzk()).isEqualTo(71L);
        assertThat(r.grossEur()).isEqualTo(3.52);
    }

    // ─── computeCzk (CZK objednávky) ─────────────────────────────────────────

    @Test
    void computeCzk_gross121_rate21_vat21_base100() {
        PFLOrderItemDAO item = PFLOrderItemDAO.builder()
            .pofilId(1).price(5.0).priceCzk(121L).quantity(1).vatIncluded(true).build();
        PFLVatCalculator.Result r = PFLVatCalculator.computeCzk(List.of(item, noVatItem(2, 9.0, 1)), 0.21, 27.0);
        assertThat(r.grossCzk()).isEqualTo(121L);
        assertThat(r.vatCzk()).isEqualTo(21L);
        assertThat(r.baseCzk()).isEqualTo(100L);
        assertThat(r.grossEur()).isEqualTo(4.49); // 121/27 = 4,481… → 4,49
        assertThat(r.vatEur()).isEqualTo(0.78);   // 21/27 = 0,777… → 0,78
        assertThat(r.baseEur()).isEqualTo(3.71);  // 4,49 − 0,78 v BigDecimal
        assertThat(Double.toString(r.baseEur())).isEqualTo("3.71");
    }

    @Test
    void computeCzk_missingPriceCzk_fallbackFromEur() {
        PFLVatCalculator.Result r = PFLVatCalculator.computeCzk(List.of(vatItem(1, 2.0, 2)), 0.21, 27.0);
        assertThat(r.grossCzk()).isEqualTo(108L);
    }

    @Test
    void computeCzk_noVatItems_zeros() {
        PFLVatCalculator.Result r = PFLVatCalculator.computeCzk(List.of(noVatItem(1, 2.0, 1)), 0.21, 27.0);
        assertThat(r.grossCzk()).isZero();
        assertThat(r.grossEur()).isZero();
    }
}
