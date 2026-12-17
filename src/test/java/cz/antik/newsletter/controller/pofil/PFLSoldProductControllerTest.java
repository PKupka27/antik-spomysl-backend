package cz.antik.newsletter.controller.pofil;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import cz.antik.newsletter.model.pofil.dao.PFLArchivedProductDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.repository.pofil.PFLSoldProductRepository;
import cz.antik.newsletter.service.pofil.PFLExchangeRateService;

@ExtendWith(MockitoExtension.class)
class PFLSoldProductControllerTest {

    @Mock MongoTemplate mongoTemplate;
    @Mock PFLExchangeRateService exchangeRateService;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        lenient().when(exchangeRateService.current()).thenReturn(new PFLExchangeRateService.Rates(27.0, 1.30, 27.0, false, false, false));
        PFLSoldProductController controller = new PFLSoldProductController(new PFLSoldProductRepository(mongoTemplate), exchangeRateService);
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new PFLRestControllerAdvice()).build();
    }

    private static PFLProductDAO stramberk() {
        PFLProductDAO p = new PFLProductDAO();
        p.setPofilId(288615);
        p.setIdent(321115);
        p.setTitle("Štramberk");
        p.setPrice(4.5);
        p.setAdminStatus("SOLD");
        p.setStock(0);
        p.setSoldAt(1794834439L);
        p.setSoldOrderNumber("202600025");
        p.setReservedOrders(List.of("202600025"));
        p.setDescription("nemá se vracet");
        return p;
    }

    @Test
    void list_returnsArchiveShape_filtersSoldWithSoldAt_sortsBySoldAtDesc() throws Exception {
        when(mongoTemplate.count(any(Query.class), eq(PFLProductDAO.class))).thenReturn(432L);
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of(stramberk()));

        mvc.perform(get("/pofil/sold-products"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(432))
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.pageSize").value(30))
            .andExpect(jsonPath("$.totalPages").value(15))
            .andExpect(jsonPath("$.items[0].ident").value(321115))
            .andExpect(jsonPath("$.items[0].pofilId").value(288615))
            .andExpect(jsonPath("$.items[0].soldAt").value("1794834439"))
            .andExpect(jsonPath("$.items[0].soldOrderNumber").value("202600025"))
            .andExpect(jsonPath("$.items[0].reservedOrders").doesNotExist())
            .andExpect(jsonPath("$.items[0].description").doesNotExist());

        ArgumentCaptor<Query> cap = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(cap.capture(), eq(PFLProductDAO.class));
        Query q = cap.getValue();
        Document filter = q.getQueryObject();
        assertThat(filter.get("adminStatus")).isEqualTo("SOLD");
        assertThat(filter.get("soldAt")).isEqualTo(new Document("$ne", null));
        assertThat(q.getSortObject()).isEqualTo(new Document("soldAt", -1).append("pofilId", -1));
        assertThat(q.getLimit()).isEqualTo(30);
        assertThat(q.getSkip()).isZero();

        // nikdy nesahá na legacy archiv
        verify(mongoTemplate, never()).find(any(Query.class), eq(PFLArchivedProductDAO.class));
    }

    @Test
    void numericQuery_orsIdentPofilIdTitle() throws Exception {
        when(mongoTemplate.count(any(Query.class), eq(PFLProductDAO.class))).thenReturn(1L);
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of(stramberk()));

        mvc.perform(get("/pofil/sold-products").param("query", " 321115 "))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].title").value("Štramberk"));

        ArgumentCaptor<Query> cap = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(cap.capture(), eq(PFLProductDAO.class));
        String json = cap.getValue().getQueryObject().toJson();
        assertThat(json).contains("\"ident\": 321115").contains("\"pofilId\": 321115")
            .contains("\"adminStatus\": \"SOLD\"").contains("\"soldAt\": {\"$ne\": null}");
    }

    @Test
    void missingSoldOrderNumber_fallsBackToReservedOrders() {
        PFLProductDAO p = stramberk();
        p.setSoldOrderNumber(null);
        assertThat(PFLSoldProductController.toDTO(p, 27.0, 27.0).getReservedOrders()).containsExactly("202600025");
        assertThat(PFLSoldProductController.toDTO(p, 27.0, 27.0).getSoldOrderNumber()).isNull();
    }

    @Test
    void invalidPaging_returns400() throws Exception {
        mvc.perform(get("/pofil/sold-products").param("size", "500")).andExpect(status().isBadRequest());
        mvc.perform(get("/pofil/sold-products").param("page", "-1")).andExpect(status().isBadRequest());
    }

    @Test
    void toDTO_priceFromPriceCzk_eurRoundedUp() {
        PFLProductDAO p = stramberk();
        p.setPriceCzk(55L);
        assertThat(PFLSoldProductController.toDTO(p, 27.0, 27.0).getPriceCzk()).isEqualTo(55L);
        assertThat(PFLSoldProductController.toDTO(p, 27.0, 27.0).getPrice()).isEqualTo(2.04);
    }

    @Test
    void toDTO_missingPriceCzk_fallsBackToEurTimesRate() {
        PFLProductDAO p = stramberk(); // price 4.5, bez priceCzk → round(121.5) = 122 Kč → 4,52 €
        assertThat(PFLSoldProductController.toDTO(p, 27.0, 27.0).getPriceCzk()).isEqualTo(122L);
        assertThat(PFLSoldProductController.toDTO(p, 27.0, 27.0).getPrice()).isEqualTo(4.52);
    }

    @Test
    void list_projectionIncludesPriceCzk() throws Exception {
        when(mongoTemplate.count(any(Query.class), eq(PFLProductDAO.class))).thenReturn(0L);
        mvc.perform(get("/pofil/sold-products")).andExpect(status().isOk());
        ArgumentCaptor<Query> cap = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(cap.capture(), eq(PFLProductDAO.class));
        assertThat(cap.getValue().getFieldsObject().toJson()).contains("\"priceCzk\"");
    }
}
