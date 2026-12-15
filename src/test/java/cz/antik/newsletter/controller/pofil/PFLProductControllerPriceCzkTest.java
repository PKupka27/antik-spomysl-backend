package cz.antik.newsletter.controller.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.mappers.PFLProductMapperImpl;
import cz.antik.newsletter.repository.pofil.PFLCategoryRepository;
import cz.antik.newsletter.repository.pofil.PFLProductRepository;
import cz.antik.newsletter.service.pofil.PFLProductServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * priceCzk přes /pofil/products: GET ho vrací (null, když v DB chybí), price se nemění,
 * a PATCH od klienta ho nemůže přepsat ani smazat. Reálná služba + mapper, mockované repozitáře.
 */
class PFLProductControllerPriceCzkTest {

    private PFLProductRepository productRepository;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        productRepository = mock(PFLProductRepository.class);
        PFLCategoryRepository categoryRepository = mock(PFLCategoryRepository.class);
        when(categoryRepository.findAllById(anyCollection())).thenReturn(List.of());
        PFLProductServiceImpl service =
            new PFLProductServiceImpl(productRepository, categoryRepository, new PFLProductMapperImpl());
        mockMvc = MockMvcBuilders.standaloneSetup(new PFLProductController(service)).build();
    }

    @Test
    void getProducts_returnsPriceCzkOrNull_priceUnchanged() throws Exception {
        PFLProductDAO migrated = PFLProductDAO.builder().pofilId(1).price(2.0).priceCzk(54L).build();
        PFLProductDAO legacy = PFLProductDAO.builder().pofilId(2).price(3.5).build();
        when(productRepository.search(any(), any(), any()))
            .thenReturn(new PageImpl<>(List.of(migrated, legacy), PageRequest.of(0, 30), 2));

        mockMvc.perform(get("/pofil/products"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].priceCzk").value(54))
            .andExpect(jsonPath("$.items[0].price").value(2.0))
            .andExpect(jsonPath("$.items[1].priceCzk").doesNotExist())
            .andExpect(jsonPath("$.items[1].price").value(3.5));
    }

    @Test
    void getProduct_returnsPriceCzk() throws Exception {
        when(productRepository.findByPofilId(1))
            .thenReturn(Optional.of(PFLProductDAO.builder().pofilId(1).price(2.0).priceCzk(54L).build()));

        mockMvc.perform(get("/pofil/products/1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.priceCzk").value(54))
            .andExpect(jsonPath("$.price").value(2.0));
    }

    @Test
    void patch_keepsExistingPriceCzk_evenIfClientSendsOther() throws Exception {
        PFLProductDAO existing = PFLProductDAO.builder().pofilId(1).price(2.0).priceCzk(54L).build();
        when(productRepository.findByPofilId(1)).thenReturn(Optional.of(existing));

        mockMvc.perform(patch("/pofil/products/1")
                .contentType("application/json")
                .content("{\"vatIncluded\":true,\"priceCzk\":999,\"price\":1.0}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.priceCzk").value(54))
            .andExpect(jsonPath("$.vatIncluded").value(true));

        ArgumentCaptor<PFLProductDAO> saved = ArgumentCaptor.forClass(PFLProductDAO.class);
        verify(productRepository).save(saved.capture());
        assertThat(saved.getValue().getPriceCzk()).isEqualTo(54L);
        assertThat(saved.getValue().getPrice()).isEqualTo(2.0);
        assertThat(saved.getValue().getVatIncluded()).isTrue();
    }
}
