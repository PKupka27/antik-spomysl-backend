package cz.antik.newsletter.controller.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import org.bson.Document;

import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.mappers.PFLProductMapperImpl;
import cz.antik.newsletter.repository.pofil.PFLCategoryRepository;
import cz.antik.newsletter.service.pofil.PFLAdminProductServiceImpl;
import cz.antik.newsletter.service.pofil.PFLExchangeRateService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** /pofil/admin/products přes MockMvc: reálná služba + mapper, mockovaný MongoTemplate, kurz pro zákazníky 24. */
@ExtendWith(MockitoExtension.class)
class PFLAdminProductControllerTest {

    @Mock MongoTemplate mongoTemplate;
    @Mock PFLCategoryRepository categoryRepository;
    @Mock PFLExchangeRateService exchangeRateService;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        lenient().when(exchangeRateService.current())
            .thenReturn(new PFLExchangeRateService.Rates(27.0, 1.30, 24.0, false, false, false));
        lenient().when(categoryRepository.findAllById(any())).thenReturn(List.of());
        lenient().when(mongoTemplate.find(any(Query.class), eq(PFLOrderDAO.class))).thenReturn(List.of());
        PFLAdminProductServiceImpl service = new PFLAdminProductServiceImpl(
            mongoTemplate, categoryRepository, new PFLProductMapperImpl(), exchangeRateService);
        mvc = MockMvcBuilders.standaloneSetup(new PFLAdminProductController(service))
            .setControllerAdvice(new PFLRestControllerAdvice()).build();
    }

    private static PFLProductDAO product() {
        return PFLProductDAO.builder().pofilId(1).ident(11).title("Praha").priceCzk(55L).price(9.99)
            .stock(1).adminStatus("FOR_SALE").soldOrderNumber(null).insertedAt(1700000000L).build();
    }

    private void stubLoad(PFLProductDAO dao) {
        when(mongoTemplate.findOne(any(Query.class), eq(PFLProductDAO.class))).thenReturn(dao);
    }

    @Test
    void list_noStore_shapeAndPrices() throws Exception {
        PFLProductDAO sold = product();
        sold.setAdminStatus("SOLD");
        sold.setStock(0);
        sold.setSoldAt(1794834439L);
        sold.setReservedOrders(List.of("202600025"));
        when(mongoTemplate.count(any(Query.class), eq(PFLProductDAO.class))).thenReturn(1L);
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of(sold));

        mvc.perform(get("/pofil/admin/products").param("status", "SOLD"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.pageSize").value(30))
            .andExpect(jsonPath("$.totalPages").value(1))
            .andExpect(jsonPath("$.items[0].pofilId").value(1))
            .andExpect(jsonPath("$.items[0].priceCzk").value(55))
            .andExpect(jsonPath("$.items[0].priceEur").value(2.30))
            .andExpect(jsonPath("$.items[0].soldAt").value("1794834439"))
            .andExpect(jsonPath("$.items[0].reservedOrders[0]").value("202600025"))
            .andExpect(jsonPath("$.items[0].insertedAt").value("1700000000"))
            .andExpect(jsonPath("$.items[0].description").doesNotExist());
    }

    @Test
    void list_allWithPriceSort_400() throws Exception {
        mvc.perform(get("/pofil/admin/products").param("status", "ALL").param("sort", "price_asc"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Pro všechny stavy lze řadit jen podle ID."));
    }

    @Test
    void list_invalidParams_400() throws Exception {
        mvc.perform(get("/pofil/admin/products").param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/pofil/admin/products").param("status", "DELETED")).andExpect(status().isBadRequest());
        mvc.perform(get("/pofil/admin/products").param("query", "x".repeat(101))).andExpect(status().isBadRequest());
        verify(mongoTemplate, never()).find(any(Query.class), eq(PFLProductDAO.class));
    }

    @Test
    void detail_noStore_notFound404() throws Exception {
        stubLoad(product());
        mvc.perform(get("/pofil/admin/products/1"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.activeOrderNumbers").isArray())
            .andExpect(jsonPath("$.activeOrderNumbers").isEmpty());

        when(mongoTemplate.findOne(any(Query.class), eq(PFLProductDAO.class))).thenReturn(null);
        mvc.perform(get("/pofil/admin/products/2"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error").value("Product not found: 2"));
    }

    @Test
    void patch_titleOnly_ignoresUnknownFields_setsOnlyTitle() throws Exception {
        stubLoad(product());
        PFLProductDAO saved = product();
        saved.setTitle("Brno");
        ArgumentCaptor<Update> upd = ArgumentCaptor.forClass(Update.class);
        when(mongoTemplate.findAndModify(any(Query.class), upd.capture(), any(FindAndModifyOptions.class),
            eq(PFLProductDAO.class))).thenReturn(saved);

        mvc.perform(patch("/pofil/admin/products/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Brno\",\"price\":1.0,\"priceEur\":3.0,\"imageFrontUrl\":\"x\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("Brno"))
            .andExpect(jsonPath("$.priceEur").value(2.30));

        assertThat(upd.getValue().getUpdateObject()).isEqualTo(new Document("$set", new Document("title", "Brno")));
    }

    @Test
    void patch_emptyBody_400() throws Exception {
        stubLoad(product());
        mvc.perform(patch("/pofil/admin/products/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Žádná změna k uložení."));
    }

    @Test
    void patch_invalidCondition_validationFields() throws Exception {
        mvc.perform(patch("/pofil/admin/products/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"condition\":\"bad\",\"priceCzk\":0}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("VALIDATION"))
            .andExpect(jsonPath("$.fields.condition").exists())
            .andExpect(jsonPath("$.fields.priceCzk").exists());
    }

    @Test
    void patch_forSaleZeroStock_400() throws Exception {
        stubLoad(product());
        mvc.perform(patch("/pofil/admin/products/1").contentType(MediaType.APPLICATION_JSON).content("{\"stock\":0}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").isString());
    }

    @Test
    void patch_activeOrder_409WithOrderNumbers() throws Exception {
        stubLoad(product());
        PFLOrderDAO order = new PFLOrderDAO();
        order.setOrderNumber("202600031");
        when(mongoTemplate.find(any(Query.class), eq(PFLOrderDAO.class))).thenReturn(List.of(order));

        mvc.perform(patch("/pofil/admin/products/1").contentType(MediaType.APPLICATION_JSON).content("{\"stock\":2}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("PRODUCT_HAS_ACTIVE_ORDER"))
            .andExpect(jsonPath("$.detail").value(
                "Produkt má aktivní objednávku (202600031). Sklad ani stav nelze měnit, dokud se objednávka nedoručí nebo nestornuje."))
            .andExpect(jsonPath("$.orderNumbers[0]").value("202600031"));
    }

    @Test
    void patch_concurrentChange_409ProductChanged() throws Exception {
        stubLoad(product());
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class),
            eq(PFLProductDAO.class))).thenReturn(null);

        mvc.perform(patch("/pofil/admin/products/1").contentType(MediaType.APPLICATION_JSON).content("{\"stock\":2}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("PRODUCT_CHANGED"))
            .andExpect(jsonPath("$.detail").isString())
            .andExpect(jsonPath("$.orderNumbers").doesNotExist());
    }
}
