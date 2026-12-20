package cz.antik.newsletter.service.pofil;

import org.bson.Document;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.dao.PFLCategoryDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRefDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminProductDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminProductPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminProductUpdateRequest;
import cz.antik.newsletter.model.pofil.mappers.PFLProductMapperImpl;
import cz.antik.newsletter.repository.pofil.PFLCategoryRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Admin výpis/detail/editace pofil produktů: kontrola Query/Update předávaných do MongoTemplate,
 * cen (kurz pro zákazníky 24), ochrany aktivních objednávek a kategorií.
 */
@ExtendWith(MockitoExtension.class)
class PFLAdminProductServiceImplTest {

    @Mock MongoTemplate mongoTemplate;
    @Mock PFLCategoryRepository categoryRepository;
    @Mock PFLExchangeRateService exchangeRateService;

    PFLAdminProductServiceImpl service;

    /** Strom: 1304→510→193→112→111→2→1, 4930→4929→3→1, 357→349→70→3→1, 230→221→3. */
    static final Map<Integer, PFLCategoryDAO> CATEGORIES = categories(
        1, null, 2, 1, 111, 2, 112, 111, 193, 112, 510, 193, 1304, 510,
        3, 1, 4929, 3, 4930, 4929, 70, 3, 349, 70, 357, 349, 221, 3, 230, 221);

    static Map<Integer, PFLCategoryDAO> categories(Integer... idParent) {
        Map<Integer, PFLCategoryDAO> m = new java.util.HashMap<>();
        for (int i = 0; i < idParent.length; i += 2) {
            m.put(idParent[i], PFLCategoryDAO.builder().id(idParent[i]).parentId(idParent[i + 1])
                .nameCs("Kat " + idParent[i]).build());
        }
        return m;
    }

    @BeforeEach
    void setUp() {
        lenient().when(exchangeRateService.current())
            .thenReturn(new PFLExchangeRateService.Rates(27.0, 1.30, 24.0, false, false, false));
        lenient().when(categoryRepository.findAllById(any())).thenAnswer(inv -> {
            Collection<Integer> ids = new ArrayList<>();
            ((Iterable<Integer>) inv.getArgument(0)).forEach(ids::add);
            return ids.stream().map(CATEGORIES::get).filter(java.util.Objects::nonNull).toList();
        });
        lenient().when(mongoTemplate.find(any(Query.class), eq(PFLOrderDAO.class))).thenReturn(List.of());
        service = new PFLAdminProductServiceImpl(mongoTemplate, categoryRepository, new PFLProductMapperImpl(), exchangeRateService);
    }

    private static PFLProductDAO product() {
        return PFLProductDAO.builder()
            .id("x").pofilId(304062).ident(321115).title("Štramberk").description("popis")
            .price(9.99).priceCzk(55L).stock(1).adminStatus("FOR_SALE").vatIncluded(false)
            .publisher("Vydavatel").categoryId(1304)
            .categoryIds(List.of(1304, 510, 193, 112, 111, 2, 1, 4930, 4929, 3, 357, 349, 70, 230, 221))
            .insertedAt(1700000000L).build();
    }

    private void stubLoad(PFLProductDAO dao) {
        when(mongoTemplate.findOne(any(Query.class), eq(PFLProductDAO.class))).thenReturn(dao);
    }

    private void stubOrders(String... numbers) {
        List<PFLOrderDAO> orders = new ArrayList<>();
        for (String n : numbers) {
            PFLOrderDAO o = new PFLOrderDAO();
            o.setOrderNumber(n);
            orders.add(o);
        }
        when(mongoTemplate.find(any(Query.class), eq(PFLOrderDAO.class))).thenReturn(orders);
    }

    private ArgumentCaptor<Update> stubSave(PFLProductDAO returned) {
        ArgumentCaptor<Update> cap = ArgumentCaptor.forClass(Update.class);
        when(mongoTemplate.findAndModify(any(Query.class), cap.capture(), any(FindAndModifyOptions.class),
            eq(PFLProductDAO.class))).thenReturn(returned);
        return cap;
    }

    private Query capturedModifyQuery() {
        ArgumentCaptor<Query> cap = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).findAndModify(cap.capture(), any(Update.class), any(FindAndModifyOptions.class),
            eq(PFLProductDAO.class));
        return cap.getValue();
    }

    private Query capturedFindQuery() {
        ArgumentCaptor<Query> cap = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(cap.capture(), eq(PFLProductDAO.class));
        return cap.getValue();
    }

    // ─── Výpis ───────────────────────────────────────────────────────────────

    @Test
    void search_all_hasNoStatusNorStockFilter_sortsByPofilIdDesc_excludesDescription() {
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of(product()));
        when(mongoTemplate.count(any(Query.class), eq(PFLProductDAO.class))).thenReturn(61L);

        PFLAdminProductPageDTO page = service.search("ALL", null, null, null, 0, 30);

        Query q = capturedFindQuery();
        assertThat(q.getQueryObject().toJson()).doesNotContain("adminStatus").doesNotContain("stock");
        assertThat(q.getSortObject()).isEqualTo(new Document("pofilId", -1));
        assertThat(q.getFieldsObject()).isEqualTo(new Document("description", 0));
        assertThat(page.getTotal()).isEqualTo(61);
        assertThat(page.getTotalPages()).isEqualTo(3);
        assertThat(page.getPageSize()).isEqualTo(30);
        assertThat(page.getItems()).singleElement().satisfies(i -> {
            assertThat(i.getDescription()).isNull();
            assertThat(i.getActiveOrderNumbers()).isNull();
            assertThat(i.getExtraCategories()).isNull();
            assertThat(i.getCategoryName()).isEqualTo("Kat 1304");
            assertThat(i.getInsertedAt()).isEqualTo("1700000000");
        });
    }

    @Test
    void search_nullStatus_meansAll() {
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of());
        service.search(null, null, null, "id_asc", 0, 30);
        Query q = capturedFindQuery();
        assertThat(q.getQueryObject()).isEmpty();
        assertThat(q.getSortObject()).isEqualTo(new Document("pofilId", 1));
    }

    @Test
    void search_sold_filtersByStatus_defaultSortInsertedAtDesc_noStockFilter() {
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of());
        service.search("SOLD", null, null, "", 2, 10);
        Query q = capturedFindQuery();
        assertThat(q.getQueryObject()).isEqualTo(new Document("adminStatus", "SOLD"));
        assertThat(q.getSortObject()).isEqualTo(new Document("insertedAt", -1));
        assertThat(q.getSkip()).isEqualTo(20);
        assertThat(q.getLimit()).isEqualTo(10);
    }

    @Test
    void search_priceSort_onlyByPriceCzk() {
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of());
        service.search("FOR_SALE", null, null, "price_desc", 0, 30);
        assertThat(capturedFindQuery().getSortObject()).isEqualTo(new Document("priceCzk", -1));
    }

    @Test
    void search_numericQuery_matchesPofilIdAndIdent() {
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of());
        service.search("ALL", "321115", null, null, 0, 30);
        String json = capturedFindQuery().getQueryObject().toJson();
        assertThat(json).contains("\"pofilId\": 321115").contains("\"ident\": 321115")
            .contains("title").contains("description");
    }

    @Test
    void search_categoryId_filtersCategoryIdsContains() {
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of());
        service.search("HIDDEN", null, 1304, "title_asc", 0, 30);
        Query q = capturedFindQuery();
        assertThat(q.getQueryObject().toJson()).contains("\"categoryIds\": 1304").contains("\"adminStatus\": \"HIDDEN\"");
        assertThat(q.getSortObject()).isEqualTo(new Document("title", 1));
    }

    @Test
    void search_allWithPriceSort_rejected() {
        assertThatThrownBy(() -> service.search("ALL", null, null, "price_asc", 0, 30))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Pro všechny stavy lze řadit jen podle ID.");
        verify(mongoTemplate, never()).find(any(Query.class), eq(PFLProductDAO.class));
    }

    @Test
    void search_unknownStatusOrSort_rejected() {
        assertThatThrownBy(() -> service.search("DELETED", null, null, null, 0, 30))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.search("SOLD", null, null, "random", 0, 30))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void prices_customerRate_roundedUpToCents_legacyFallbackInternalRate() {
        PFLProductDAO p55 = PFLProductDAO.builder().pofilId(1).priceCzk(55L).price(9.99).build();
        PFLProductDAO p54 = PFLProductDAO.builder().pofilId(2).priceCzk(54L).build();
        PFLProductDAO legacy = PFLProductDAO.builder().pofilId(3).price(2.0).build();
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(List.of(p55, p54, legacy));

        List<PFLAdminProductDTO> items = service.search("ALL", null, null, null, 0, 30).getItems();

        assertThat(items.get(0).getPriceCzk()).isEqualTo(55L);
        assertThat(items.get(0).getPriceEur()).isEqualTo(2.30); // 55/24, ne 55/27 = 2.04
        assertThat(items.get(1).getPriceEur()).isEqualTo(2.25);
        assertThat(items.get(2).getPriceCzk()).isEqualTo(54L);  // round(2.0 × 27)
        assertThat(items.get(2).getPriceEur()).isEqualTo(2.25);
    }

    // ─── Detail ──────────────────────────────────────────────────────────────

    @Test
    void get_returnsExtraCategoriesLeavesWithoutMain_andActiveOrders() {
        PFLProductDAO dao = product();
        dao.setLocation("Štramberk");
        stubLoad(dao);
        stubOrders("202600031");

        PFLAdminProductDTO dto = service.get(304062);

        assertThat(dto.getExtraCategories()).extracting(PFLAdminCategoryRefDTO::getId).containsExactly(4930, 357, 230);
        assertThat(dto.getExtraCategories().get(0).getNameCs()).isEqualTo("Kat 4930");
        assertThat(dto.getCategoryName()).isEqualTo("Kat 1304");
        assertThat(dto.getActiveOrderNumbers()).containsExactly("202600031");
        assertThat(dto.getDescription()).isEqualTo("popis");
        assertThat(dto.getLocation()).isEqualTo("Štramberk");

        ArgumentCaptor<Query> cap = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(cap.capture(), eq(PFLOrderDAO.class));
        Document q = cap.getValue().getQueryObject();
        assertThat(q.get("items.pofilId")).isEqualTo(304062);
        assertThat(q.toJson()).contains("PENDING", "CONFIRMED", "PROCESSING", "SHIPPED")
            .doesNotContain("DELIVERED").doesNotContain("CANCELLED");
    }

    @Test
    void get_notFound() {
        when(mongoTemplate.findOne(any(Query.class), eq(PFLProductDAO.class))).thenReturn(null);
        assertThatThrownBy(() -> service.get(9))
            .isInstanceOf(PFLNotFoundException.class).hasMessage("Product not found: 9");
    }

    // ─── Editace ─────────────────────────────────────────────────────────────

    @Test
    void update_titleOnly_setsOnlyTitle_guardOnlyPofilId_noSave() {
        stubLoad(product());
        PFLProductDAO saved = product();
        saved.setTitle("Nový");
        ArgumentCaptor<Update> upd = stubSave(saved);

        PFLAdminProductDTO dto = service.update(304062,
            PFLAdminProductUpdateRequest.builder().title("  Nový ").build());

        assertThat(upd.getValue().getUpdateObject())
            .isEqualTo(new Document("$set", new Document("title", "Nový")));
        assertThat(capturedModifyQuery().getQueryObject()).isEqualTo(new Document("pofilId", 304062));
        assertThat(dto.getTitle()).isEqualTo("Nový");
        assertThat(dto.getActiveOrderNumbers()).isEmpty();
        verify(mongoTemplate, never()).save(any());
        verify(mongoTemplate, never()).save(any(), any());
    }

    @Test
    void update_priceCzk_writtenAsLong_neverLegacyPrice() {
        stubLoad(product());
        ArgumentCaptor<Update> upd = stubSave(product());

        service.update(304062, PFLAdminProductUpdateRequest.builder().priceCzk(60L).build());

        Document set = (Document) upd.getValue().getUpdateObject().get("$set");
        assertThat(set).containsOnlyKeys("priceCzk");
        assertThat(set.get("priceCzk")).isInstanceOf(Long.class).isEqualTo(60L);
    }

    @Test
    void update_emptyBody_rejected() {
        stubLoad(product());
        assertThatThrownBy(() -> service.update(304062, new PFLAdminProductUpdateRequest()))
            .isInstanceOf(IllegalArgumentException.class).hasMessage("Žádná změna k uložení.");
    }

    @Test
    void update_blankTitle_rejected() {
        stubLoad(product());
        assertThatThrownBy(() -> service.update(304062, PFLAdminProductUpdateRequest.builder().title("  ").build()))
            .isInstanceOf(IllegalArgumentException.class).hasMessage("Název nesmí být prázdný.");
    }

    @Test
    void update_sameValues_noWrite_returnsCurrent() {
        stubLoad(product());

        PFLAdminProductDTO dto = service.update(304062, PFLAdminProductUpdateRequest.builder()
            .title("Štramberk").priceCzk(55L).stock(1).adminStatus("FOR_SALE").vatIncluded(false)
            .publisher(" Vydavatel ").build());

        assertThat(dto.getTitle()).isEqualTo("Štramberk");
        verify(mongoTemplate, never()).findAndModify(any(Query.class), any(Update.class),
            any(FindAndModifyOptions.class), eq(PFLProductDAO.class));
    }

    @Test
    void update_emptyOptionalText_unsets_techniqueLowerCase() {
        stubLoad(product());
        ArgumentCaptor<Update> upd = stubSave(product());

        service.update(304062, PFLAdminProductUpdateRequest.builder().publisher("  ").technique("MF")
            .photographer("").build());

        Document u = upd.getValue().getUpdateObject();
        assertThat(u.get("$unset", Document.class)).containsOnlyKeys("publisher"); // photographer už chybí
        assertThat(u.get("$set", Document.class)).isEqualTo(new Document("technique", "mf"));
    }

    @Test
    void update_forSaleWithZeroStock_rejected() {
        stubLoad(product());
        assertThatThrownBy(() -> service.update(304062, PFLAdminProductUpdateRequest.builder().stock(0).build()))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("FOR_SALE");
    }

    @Test
    void update_soldWithStock_rejected() {
        stubLoad(product());
        assertThatThrownBy(() -> service.update(304062,
            PFLAdminProductUpdateRequest.builder().adminStatus("SOLD").build()))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("SOLD");
    }

    @Test
    void update_reservedStatusNotCheckedWhenOnlyStockChanges() {
        PFLProductDAO dao = product();
        dao.setAdminStatus("RESERVED");
        dao.setStock(0);
        stubLoad(dao);
        stubSave(dao);

        service.update(304062, PFLAdminProductUpdateRequest.builder().stock(2).build());

        assertThat(capturedModifyQuery().getQueryObject())
            .isEqualTo(new Document("pofilId", 304062).append("stock", 0).append("adminStatus", "RESERVED"));
    }

    @Test
    void update_soldToForSale_unsetsSoldFields_guardsOriginalStockAndStatus() {
        PFLProductDAO dao = product();
        dao.setAdminStatus("SOLD");
        dao.setStock(0);
        dao.setSoldAt(1794834439L);
        dao.setSoldOrderNumber("202600025");
        stubLoad(dao);
        ArgumentCaptor<Update> upd = stubSave(product());

        service.update(304062, PFLAdminProductUpdateRequest.builder().adminStatus("FOR_SALE").stock(1).build());

        Document u = upd.getValue().getUpdateObject();
        assertThat(u.get("$set", Document.class)).isEqualTo(new Document("stock", 1).append("adminStatus", "FOR_SALE"));
        assertThat(u.get("$unset", Document.class)).containsOnlyKeys("soldAt", "soldOrderNumber");
        assertThat(capturedModifyQuery().getQueryObject())
            .isEqualTo(new Document("pofilId", 304062).append("stock", 0).append("adminStatus", "SOLD"));
    }

    @Test
    void update_manualSold_doesNotSetSoldAt() {
        stubLoad(product());
        ArgumentCaptor<Update> upd = stubSave(product());

        service.update(304062, PFLAdminProductUpdateRequest.builder().adminStatus("SOLD").stock(0).build());

        Document u = upd.getValue().getUpdateObject();
        assertThat(u.get("$set", Document.class)).doesNotContainKey("soldAt");
        assertThat(u).doesNotContainKey("$unset");
    }

    @Test
    void update_nullStoredStatus_guardUsesNull() {
        PFLProductDAO dao = product();
        dao.setAdminStatus(null);
        dao.setStock(null);
        stubLoad(dao);
        stubSave(product());

        service.update(304062, PFLAdminProductUpdateRequest.builder().adminStatus("HIDDEN").build());

        Document q = capturedModifyQuery().getQueryObject();
        assertThat(q.containsKey("stock")).isTrue();
        assertThat(q.get("stock")).isNull();
        assertThat(q.get("adminStatus")).isNull();
    }

    @Test
    void update_activeOrder_blocksStockChange() {
        stubLoad(product());
        stubOrders("202600031", "202600032");

        assertThatThrownBy(() -> service.update(304062, PFLAdminProductUpdateRequest.builder().stock(3).build()))
            .isInstanceOfSatisfying(PFLProductConflictException.class, ex -> {
                assertThat(ex.getCode()).isEqualTo("PRODUCT_HAS_ACTIVE_ORDER");
                assertThat(ex.getOrderNumbers()).containsExactly("202600031", "202600032");
                assertThat(ex.getDetail()).contains("202600031, 202600032");
            });
        verify(mongoTemplate, never()).findAndModify(any(Query.class), any(Update.class),
            any(FindAndModifyOptions.class), eq(PFLProductDAO.class));
    }

    @Test
    void update_activeOrder_allowsPriceChange() {
        stubLoad(product());
        stubOrders("202600031");
        ArgumentCaptor<Update> upd = stubSave(product());

        PFLAdminProductDTO dto = service.update(304062, PFLAdminProductUpdateRequest.builder().priceCzk(70L).build());

        assertThat(upd.getValue().getUpdateObject().get("$set", Document.class)).containsOnlyKeys("priceCzk");
        assertThat(dto.getActiveOrderNumbers()).containsExactly("202600031");
    }

    @Test
    void update_concurrentChange_conflict() {
        stubLoad(product());
        stubSave(null);

        assertThatThrownBy(() -> service.update(304062, PFLAdminProductUpdateRequest.builder().stock(2).build()))
            .isInstanceOfSatisfying(PFLProductConflictException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("PRODUCT_CHANGED"));
        assertThat(capturedModifyQuery().getQueryObject())
            .isEqualTo(new Document("pofilId", 304062).append("stock", 1).append("adminStatus", "FOR_SALE"));
    }

    // ─── Kategorie ───────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    @Test
    void update_categories_unionOfAncestorChains() {
        stubLoad(product());
        ArgumentCaptor<Update> upd = stubSave(product());

        service.update(304062, PFLAdminProductUpdateRequest.builder().categoryId(1304).extraCategoryIds(List.of(357)).build());

        Document set = upd.getValue().getUpdateObject().get("$set", Document.class);
        assertThat(set.get("categoryId")).isEqualTo(1304);
        List<Integer> ids = (List<Integer>) set.get("categoryIds");
        assertThat(ids).doesNotHaveDuplicates()
            .containsExactlyInAnyOrder(1304, 510, 193, 112, 111, 2, 1, 357, 349, 70, 3);
    }

    @SuppressWarnings("unchecked")
    @Test
    void update_mainCategoryOnly_keepsDerivedExtras() {
        stubLoad(product());
        ArgumentCaptor<Update> upd = stubSave(product());

        service.update(304062, PFLAdminProductUpdateRequest.builder().categoryId(221).build());

        Document set = upd.getValue().getUpdateObject().get("$set", Document.class);
        assertThat(set.get("categoryId")).isEqualTo(221);
        Set<Integer> ids = new HashSet<>((List<Integer>) set.get("categoryIds"));
        // nový hlavní 221→3→1 + vedlejší 4930, 357, 230; starý hlavní řetězec 1304… zmizí
        assertThat(ids).containsExactlyInAnyOrder(221, 3, 1, 4930, 4929, 357, 349, 70, 230);
    }

    @Test
    void update_sameCategories_noWrite() {
        stubLoad(product());
        service.update(304062, PFLAdminProductUpdateRequest.builder()
            .categoryId(1304).extraCategoryIds(List.of(4930, 357, 230)).build());
        verify(mongoTemplate, never()).findAndModify(any(Query.class), any(Update.class),
            any(FindAndModifyOptions.class), eq(PFLProductDAO.class));
    }

    @Test
    void update_unknownCategory_rejected() {
        stubLoad(product());
        assertThatThrownBy(() -> service.update(304062,
            PFLAdminProductUpdateRequest.builder().extraCategoryIds(List.of(99999)).build()))
            .isInstanceOf(IllegalArgumentException.class).hasMessage("Kategorie 99999 neexistuje.");
    }

    @Test
    void update_extraEqualsMain_orDuplicate_rejected() {
        stubLoad(product());
        assertThatThrownBy(() -> service.update(304062,
            PFLAdminProductUpdateRequest.builder().categoryId(1304).extraCategoryIds(List.of(1304)).build()))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("hlavní");
        assertThatThrownBy(() -> service.update(304062,
            PFLAdminProductUpdateRequest.builder().extraCategoryIds(List.of(357, 357)).build()))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("duplicit");
    }

    @Test
    void deriveExtraIds_ignoresUnknownCategories() {
        List<Integer> extras = PFLAdminProductServiceImpl.deriveExtraIds(
            List.of(1304, 510, 777), 1304,
            CATEGORIES.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
        assertThat(extras).isEmpty();
    }
}
