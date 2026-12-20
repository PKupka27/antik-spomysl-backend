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

import cz.antik.newsletter.model.pofil.PFLProductFilterInput;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.mappers.PFLProductMapperImpl;
import cz.antik.newsletter.repository.pofil.PFLCategoryRepository;
import cz.antik.newsletter.repository.pofil.PFLProductRepository;
import cz.antik.newsletter.service.pofil.PFLExchangeRateService;
import cz.antik.newsletter.service.pofil.PFLProductServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * priceCzk přes /pofil/products: hlavní cena v Kč, price = priceEur = priceCzk / kurz nahoru na celé centy;
 * PATCH od klienta priceCzk nepřepíše; filtr v Kč i deprecated EUR alias.
 * Reálná služba + mapper, mockované repozitáře, kurz 27.
 */
class PFLProductControllerPriceCzkTest {

    private PFLProductRepository productRepository;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        productRepository = mock(PFLProductRepository.class);
        PFLCategoryRepository categoryRepository = mock(PFLCategoryRepository.class);
        when(categoryRepository.findAllById(anyCollection())).thenReturn(List.of());
        PFLExchangeRateService exchangeRateService = mock(PFLExchangeRateService.class);
        when(exchangeRateService.current()).thenReturn(new PFLExchangeRateService.Rates(27.0, 1.30, 27.0, false, false, false));
        PFLProductServiceImpl service = new PFLProductServiceImpl(
            productRepository, categoryRepository, new PFLProductMapperImpl(), exchangeRateService);
        mockMvc = MockMvcBuilders.standaloneSetup(new PFLProductController(service)).build();
        when(productRepository.search(any(), any(), any()))
            .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 30), 0));
    }

    @Test
    void getProducts_priceIsEurRoundedUpToCentsFromPriceCzk() throws Exception {
        PFLProductDAO p54 = PFLProductDAO.builder().pofilId(1).price(9.99).priceCzk(54L).build();
        PFLProductDAO p55 = PFLProductDAO.builder().pofilId(2).price(9.99).priceCzk(55L).build();
        PFLProductDAO legacy = PFLProductDAO.builder().pofilId(3).price(2.0).build(); // fallback 54 Kč
        when(productRepository.search(any(), any(), any()))
            .thenReturn(new PageImpl<>(List.of(p54, p55, legacy), PageRequest.of(0, 30), 3));

        mockMvc.perform(get("/pofil/products"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].priceCzk").value(54))
            .andExpect(jsonPath("$.items[0].price").value(2.0))
            .andExpect(jsonPath("$.items[0].priceEur").value(2.0))
            .andExpect(jsonPath("$.items[1].priceCzk").value(55))
            .andExpect(jsonPath("$.items[1].price").value(2.04))
            .andExpect(jsonPath("$.items[2].priceCzk").value(54))
            .andExpect(jsonPath("$.items[2].price").value(2.0));
    }

    @Test
    void getProduct_returnsPriceCzkAndDerivedEur() throws Exception {
        when(productRepository.findByPofilId(1))
            .thenReturn(Optional.of(PFLProductDAO.builder().pofilId(1).price(2.0).priceCzk(55L).build()));

        mockMvc.perform(get("/pofil/products/1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.priceCzk").value(55))
            .andExpect(jsonPath("$.price").value(2.04));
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
            .andExpect(jsonPath("$.price").value(2.0))
            .andExpect(jsonPath("$.vatIncluded").value(true));

        ArgumentCaptor<PFLProductDAO> saved = ArgumentCaptor.forClass(PFLProductDAO.class);
        verify(productRepository).save(saved.capture());
        assertThat(saved.getValue().getPriceCzk()).isEqualTo(54L);
        assertThat(saved.getValue().getPrice()).isEqualTo(2.0);
        assertThat(saved.getValue().getVatIncluded()).isTrue();
    }

    @Test
    void patch_withoutVatIncluded_changesNothing() throws Exception {
        PFLProductDAO existing = PFLProductDAO.builder().pofilId(1).priceCzk(54L).vatIncluded(true).build();
        when(productRepository.findByPofilId(1)).thenReturn(Optional.of(existing));

        mockMvc.perform(patch("/pofil/products/1")
                .contentType("application/json")
                .content("{}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.vatIncluded").value(true))
            .andExpect(jsonPath("$.priceCzk").value(54));

        verify(productRepository, never()).save(any());
        assertThat(existing.getVatIncluded()).isTrue();
    }

    private PFLProductFilterInput capturedFilter() {
        ArgumentCaptor<PFLProductFilterInput> cap = ArgumentCaptor.forClass(PFLProductFilterInput.class);
        verify(productRepository).search(cap.capture(), any(), any());
        return cap.getValue();
    }

    private static boolean matches54(PFLProductFilterInput f) {
        return (f.getPriceMinCzk() == null || f.getPriceMinCzk() <= 54)
            && (f.getPriceMaxCzk() == null || f.getPriceMaxCzk() >= 54);
    }

    @Test
    void filter_priceMinMaxCzk_passedThrough() throws Exception {
        mockMvc.perform(get("/pofil/products").param("priceMinCzk", "50").param("priceMaxCzk", "60"))
            .andExpect(status().isOk());
        PFLProductFilterInput f = capturedFilter();
        assertThat(f.getPriceMinCzk()).isEqualTo(50L);
        assertThat(f.getPriceMaxCzk()).isEqualTo(60L);
        assertThat(matches54(f)).isTrue();
    }

    @Test
    void filter_eurAlias_convertedToCzk_ceilMinFloorMax() throws Exception {
        mockMvc.perform(get("/pofil/products").param("priceMin", "2").param("priceMax", "2.2"))
            .andExpect(status().isOk());
        PFLProductFilterInput f = capturedFilter();
        assertThat(f.getPriceMinCzk()).isEqualTo(54L);  // ceil(2 × 27)
        assertThat(f.getPriceMaxCzk()).isEqualTo(59L);  // floor(59,4)
        assertThat(matches54(f)).isTrue();
    }

    @Test
    void filter_czkWinsOverEurAlias() throws Exception {
        mockMvc.perform(get("/pofil/products")
                .param("priceMin", "10").param("priceMinCzk", "50")
                .param("priceMax", "1").param("priceMaxCzk", "60"))
            .andExpect(status().isOk());
        PFLProductFilterInput f = capturedFilter();
        assertThat(f.getPriceMinCzk()).isEqualTo(50L);
        assertThat(f.getPriceMaxCzk()).isEqualTo(60L);
    }
}
