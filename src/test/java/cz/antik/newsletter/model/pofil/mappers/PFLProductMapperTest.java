package cz.antik.newsletter.model.pofil.mappers;

import org.junit.jupiter.api.Test;

import cz.antik.newsletter.model.pofil.dao.PFLArchivedProductDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLProductDTO;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * priceCzk: toDTO ho propouští (jen čtení), toDAO ho z DTO klienta nikdy nepřebírá.
 * price / priceEur: toDTO uloženou EUR hodnotu nepřenáší (dopočítá je PFLProductServiceImpl z priceCzk).
 */
class PFLProductMapperTest {

    private final PFLProductMapper mapper = new PFLProductMapperImpl();

    @Test
    void toDTO_passesPriceCzk() {
        PFLProductDAO dao = PFLProductDAO.builder().pofilId(1).price(2.0).priceCzk(54L).build();

        PFLProductDTO dto = mapper.toDTO(dao);

        assertThat(dto.getPriceCzk()).isEqualTo(54L);
        assertThat(dto.getPrice()).isNull();
        assertThat(dto.getPriceEur()).isNull();
    }

    @Test
    void toDTO_missingPriceCzk_isNull() {
        PFLProductDTO dto = mapper.toDTO(PFLProductDAO.builder().pofilId(1).price(2.0).build());

        assertThat(dto.getPriceCzk()).isNull();
        assertThat(dto.getPrice()).isNull();
    }

    @Test
    void toDAO_ignoresPriceCzkFromClient() {
        PFLProductDTO dto = PFLProductDTO.builder().pofilId(1).price(2.0).priceCzk(999L).build();

        PFLProductDAO dao = mapper.toDAO(dto);

        assertThat(dao.getPriceCzk()).isNull();
        assertThat(dao.getPrice()).isEqualTo(2.0);
    }

    @Test
    void archivedDao_holdsPriceCzk() {
        PFLArchivedProductDAO archived = PFLArchivedProductDAO.builder().pofilId(1).priceCzk(54L).build();

        assertThat(archived.getPriceCzk()).isEqualTo(54L);
    }
}
