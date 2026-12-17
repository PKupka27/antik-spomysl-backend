package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.Test;

import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLProductDTO;

import static org.assertj.core.api.Assertions.assertThat;

/** Kurz pro zákazníky (24) pro zobrazené EUR, interní kurz (27) jen pro fallback EUR → Kč. */
class PFLProductServiceImplPricesTest {

    private static final PFLExchangeRateService.Rates RATES =
        new PFLExchangeRateService.Rates(27.0, 1.30, 24.0, false, false, false);

    @Test
    void priceCzk55_customerRate24_eurIs2_30() {
        PFLProductDAO dao = PFLProductDAO.builder().pofilId(1).price(9.99).priceCzk(55L).build();
        PFLProductDTO dto = new PFLProductDTO();

        PFLProductServiceImpl.applyPrices(dto, dao, RATES);

        assertThat(dto.getPriceCzk()).isEqualTo(55L);
        assertThat(dto.getPrice()).isEqualTo(2.30);
        assertThat(dto.getPriceEur()).isEqualTo(2.30);
    }

    @Test
    void missingPriceCzk_fallbackUsesInternalRate27() {
        PFLProductDAO dao = PFLProductDAO.builder().pofilId(2).price(2.0).build();
        PFLProductDTO dto = new PFLProductDTO();

        PFLProductServiceImpl.applyPrices(dto, dao, RATES);

        assertThat(dto.getPriceCzk()).isEqualTo(54L); // round(2 × 27)
        assertThat(dto.getPrice()).isEqualTo(2.25);   // 54 / 24 zákaznickým kurzem
    }

    @Test
    @SuppressWarnings("deprecation")
    void deprecatedEurFilter_usesInternalRate() {
        var filter = new cz.antik.newsletter.model.pofil.PFLProductFilterInput();
        filter.setPriceMin(2.0); // deprecated alias
        PFLProductServiceImpl.applyEurPriceAlias(filter, RATES.eurCzk());
        assertThat(filter.getPriceMinCzk()).isEqualTo(54L);
    }
}
