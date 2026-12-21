package cz.antik.newsletter.service.pofil;

import com.mongodb.bulk.BulkWriteResult;
import com.mongodb.client.result.DeleteResult;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dao.PFLArchivedProductDAO;
import cz.antik.newsletter.model.pofil.dao.PFLCategoryDAO;
import cz.antik.newsletter.model.pofil.dao.PFLCounterDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryCreateRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRecountRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRecountResult;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryUpdateRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryUpdateResult;
import cz.antik.newsletter.repository.pofil.PFLCategoryRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Admin správa kategorií: kontrola Query/Update předávaných do MongoTemplate.
 * Strom: 1 ← 2 ← {3 ← 5, 4}; 100 ← 101 (úrovně 1–4).
 */
@ExtendWith(MockitoExtension.class)
class PFLAdminCategoryServiceImplTest {

    @Mock MongoTemplate mongoTemplate;
    @Mock PFLCategoryRepository categoryRepository;

    PFLAdminCategoryServiceImpl service;
    Map<Integer, PFLCategoryDAO> categories;

    static PFLCategoryDAO cat(int id, Integer parent, int level) {
        return PFLCategoryDAO.builder().id(id).parentId(parent).level(level)
            .nameCs("Kat " + id).nameEn("En " + id).slug("kat-" + id).itemCount(7).build();
    }

    @BeforeEach
    void setUp() {
        categories = new LinkedHashMap<>();
        for (PFLCategoryDAO c : List.of(cat(1, null, 1), cat(2, 1, 2), cat(3, 2, 3), cat(4, 2, 3), cat(5, 3, 4),
            cat(100, null, 1), cat(101, 100, 2))) {
            categories.put(c.getId(), c);
        }
        lenient().when(categoryRepository.findAll()).thenAnswer(inv -> new ArrayList<>(categories.values()));
        lenient().when(categoryRepository.findById(any())).thenAnswer(inv -> Optional.ofNullable(categories.get(inv.<Integer>getArgument(0))));
        lenient().when(categoryRepository.findAllBySlug(anyString())).thenReturn(List.of());
        lenient().when(mongoTemplate.remove(any(Query.class), eq(PFLCategoryDAO.class))).thenReturn(DeleteResult.acknowledged(1));
        service = new PFLAdminCategoryServiceImpl(mongoTemplate, categoryRepository);
    }

    private void stubCounts(long products, long archived) {
        lenient().when(mongoTemplate.count(any(Query.class), eq(PFLProductDAO.class))).thenReturn(products);
        lenient().when(mongoTemplate.count(any(Query.class), eq(PFLArchivedProductDAO.class))).thenReturn(archived);
    }

    private void stubMaxId(int maxId, Long counterSeq) {
        when(mongoTemplate.findOne(any(Query.class), eq(PFLCategoryDAO.class)))
            .thenReturn(PFLCategoryDAO.builder().id(maxId).build());
        when(mongoTemplate.findById(PFLAdminCategoryServiceImpl.COUNTER_ID, PFLCounterDAO.class))
            .thenReturn(counterSeq == null ? null : PFLCounterDAO.builder().id("pflCategory-id").seq(counterSeq).build());
    }

    private static PFLAdminCategoryCreateRequest create(String name, Integer parentId) {
        return PFLAdminCategoryCreateRequest.builder().nameCs(name).parentId(parentId).build();
    }

    private Document lastCategoryUpdate() {
        ArgumentCaptor<UpdateDefinition> u = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongoTemplate).updateFirst(any(Query.class), u.capture(), eq(PFLCategoryDAO.class));
        return u.getValue().getUpdateObject();
    }

    private static String code(Throwable t) {
        return ((PFLCategoryConflictException) t).getCode();
    }

    // ─── create ───────────────────────────────────────────────────────────────

    @Test
    void create_idIsMaxPlusOne_andCounterGetsMax() {
        stubMaxId(6081, 5000L);
        when(mongoTemplate.insert(any(PFLCategoryDAO.class))).thenAnswer(inv -> inv.getArgument(0));

        PFLAdminCategoryDTO dto = service.create(create("  Litoměřice okolí ", 2));

        assertThat(dto.getId()).isEqualTo(6082);
        assertThat(dto.getLevel()).isEqualTo(3);
        assertThat(dto.getParentId()).isEqualTo(2);
        assertThat(dto.getItemCount()).isZero();
        assertThat(dto.getNameCs()).isEqualTo("Litoměřice okolí");
        assertThat(dto.getSlug()).isEqualTo("litomerice-okoli");
        ArgumentCaptor<Query> q = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<UpdateDefinition> u = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongoTemplate).upsert(q.capture(), u.capture(), eq(PFLCounterDAO.class));
        assertThat(q.getValue().getQueryObject().get("_id")).isEqualTo("pflCategory-id");
        assertThat(u.getValue().getUpdateObject().get("$max", Document.class).get("seq")).isEqualTo(6082L);
    }

    @Test
    void create_counterAboveMax_usesCounter() {
        stubMaxId(6081, 6100L);
        when(mongoTemplate.insert(any(PFLCategoryDAO.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.create(create("Nová", null)).getId()).isEqualTo(6101);
    }

    @Test
    void create_duplicateKey_retriesWithNextId() {
        stubMaxId(6081, null);
        when(mongoTemplate.insert(any(PFLCategoryDAO.class)))
            .thenThrow(new DuplicateKeyException("dup"))
            .thenAnswer(inv -> inv.getArgument(0));

        PFLAdminCategoryDTO dto = service.create(create("Nová", 2));

        ArgumentCaptor<PFLCategoryDAO> c = ArgumentCaptor.forClass(PFLCategoryDAO.class);
        verify(mongoTemplate, times(2)).insert(c.capture());
        assertThat(c.getAllValues()).extracting(PFLCategoryDAO::getId).containsExactly(6082, 6083);
        assertThat(dto.getId()).isEqualTo(6083);
    }

    @Test
    void create_slugCollision_appendsId() {
        stubMaxId(6081, null);
        when(categoryRepository.findAllBySlug("nova")).thenReturn(List.of(cat(4, 2, 3)));
        when(mongoTemplate.insert(any(PFLCategoryDAO.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.create(create("Nová", 2)).getSlug()).isEqualTo("nova-6082");
    }

    @Test
    void create_siblingDuplicate_400() {
        assertThatThrownBy(() -> service.create(create("kat  3", 2)))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("stejným názvem");
        verify(mongoTemplate, never()).insert(any(PFLCategoryDAO.class));
    }

    @Test
    void create_levelAbove10_400() {
        for (int i = 0; i < 10; i++) {
            categories.put(200 + i, cat(200 + i, i == 0 ? null : 199 + i, i + 1));
        }
        assertThatThrownBy(() -> service.create(create("Hluboko", 209)))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("úrovni 11");
    }

    @Test
    void create_missingParent_400() {
        assertThatThrownBy(() -> service.create(create("Nová", 999)))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("#999");
    }

    @Test
    void create_manualSlugUsed_400() {
        when(categoryRepository.findAllBySlug("kat-4")).thenReturn(List.of(categories.get(4)));
        PFLAdminCategoryCreateRequest req = create("Nová", 2);
        req.setSlug("kat-4");
        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("už používá kategorie #4");
    }

    // ─── update: jména / slug ─────────────────────────────────────────────────

    @Test
    void update_rename_doesNotChangeSlug() {
        PFLAdminCategoryUpdateResult r = service.update(3,
            PFLAdminCategoryUpdateRequest.builder().nameCs(" Nový název ").build(), false);

        Document upd = lastCategoryUpdate();
        Document set = upd.get("$set", Document.class);
        assertThat(set).containsEntry("nameCs", "Nový název").doesNotContainKey("slug").doesNotContainKey("parentId");
        assertThat(r.isMoved()).isFalse();
        assertThat(r.getPlan()).isNull();
        verify(mongoTemplate, never()).updateMulti(any(Query.class), any(UpdateDefinition.class), eq(PFLCategoryDAO.class));
    }

    @Test
    void update_emptyNameEn_unsets() {
        service.update(3, PFLAdminCategoryUpdateRequest.builder().nameEn("  ").build(), false);

        Document upd = lastCategoryUpdate();
        assertThat(upd.get("$unset", Document.class)).containsKey("nameEn");
        assertThat(upd).doesNotContainKey("$set");
    }

    @Test
    void update_noChange_400() {
        assertThatThrownBy(() -> service.update(3, new PFLAdminCategoryUpdateRequest(), false))
            .isInstanceOf(IllegalArgumentException.class).hasMessage("Žádná změna k uložení.");
        // stejné hodnoty = žádná změna
        assertThatThrownBy(() -> service.update(3,
            PFLAdminCategoryUpdateRequest.builder().nameCs("Kat 3").slug("kat-3").parentId(2).build(), false))
            .hasMessage("Žádná změna k uložení.");
        verify(mongoTemplate, never()).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(PFLCategoryDAO.class));
    }

    @Test
    void update_blankNameCs_400() {
        assertThatThrownBy(() -> service.update(3, PFLAdminCategoryUpdateRequest.builder().nameCs("  ").build(), false))
            .hasMessage("Název nesmí být prázdný.");
    }

    @Test
    void update_root_slugOrParent_400_butRenameAllowed() {
        assertThatThrownBy(() -> service.update(1, PFLAdminCategoryUpdateRequest.builder().slug("jiny").build(), false))
            .hasMessage("Slug hlavní kategorie nelze měnit.");
        assertThatThrownBy(() -> service.update(1, PFLAdminCategoryUpdateRequest.builder().parentId(100).build(), false))
            .hasMessage("Hlavní kategorii nelze přesunout.");

        service.update(1, PFLAdminCategoryUpdateRequest.builder().nameCs("Pohlednice").build(), false);
        assertThat(lastCategoryUpdate().get("$set", Document.class)).containsEntry("nameCs", "Pohlednice");
    }

    @Test
    void update_manualSlug_setsSlug() {
        service.update(3, PFLAdminCategoryUpdateRequest.builder().slug("novy-slug").build(), false);
        assertThat(lastCategoryUpdate().get("$set", Document.class)).containsEntry("slug", "novy-slug");
    }

    // ─── update: přesun ───────────────────────────────────────────────────────

    @Test
    void update_moveIntoOwnDescendant_400() {
        assertThatThrownBy(() -> service.update(3, PFLAdminCategoryUpdateRequest.builder().parentId(5).build(), false))
            .hasMessage("Kategorii nelze přesunout do její vlastní podkategorie.");
        assertThatThrownBy(() -> service.update(3, PFLAdminCategoryUpdateRequest.builder().parentId(3).build(), false))
            .hasMessage("Kategorii nelze přesunout do její vlastní podkategorie.");
    }

    @Test
    void update_moveToMissingParent_400() {
        assertThatThrownBy(() -> service.update(3, PFLAdminCategoryUpdateRequest.builder().parentId(999).build(), false))
            .hasMessageContaining("#999");
    }

    @Test
    void update_moveTooDeep_400() {
        for (int i = 0; i < 9; i++) {
            categories.put(200 + i, cat(200 + i, i == 0 ? null : 199 + i, i + 1)); // 208 má úroveň 9
        }
        // 3 má potomka 5 → po přesunu pod 208 by 5 byla v úrovni 11
        assertThatThrownBy(() -> service.update(3, PFLAdminCategoryUpdateRequest.builder().parentId(208).build(), false))
            .hasMessageContaining("úrovně 11");
    }

    @Test
    void update_moveDuplicateNameOnTarget_400() {
        categories.put(102, PFLCategoryDAO.builder().id(102).parentId(100).level(2).nameCs("KAT 3").slug("x").build());
        assertThatThrownBy(() -> service.update(3, PFLAdminCategoryUpdateRequest.builder().parentId(100).build(), false))
            .hasMessageContaining("stejným názvem");
    }

    @Test
    void update_moveWithoutProducts_writesLevelsThenParentLast() {
        stubCounts(0, 0);

        PFLAdminCategoryUpdateResult r = service.update(3,
            PFLAdminCategoryUpdateRequest.builder().parentId(100).build(), false);

        InOrder order = inOrder(mongoTemplate);
        ArgumentCaptor<UpdateDefinition> levels = ArgumentCaptor.forClass(UpdateDefinition.class);
        ArgumentCaptor<Query> levelQueries = ArgumentCaptor.forClass(Query.class);
        order.verify(mongoTemplate, times(2)).updateMulti(levelQueries.capture(), levels.capture(), eq(PFLCategoryDAO.class));
        ArgumentCaptor<UpdateDefinition> commit = ArgumentCaptor.forClass(UpdateDefinition.class);
        order.verify(mongoTemplate).updateFirst(any(Query.class), commit.capture(), eq(PFLCategoryDAO.class));

        assertThat(levels.getAllValues()).extracting(u -> u.getUpdateObject().get("$set", Document.class).get("level"))
            .containsExactly(2, 3);
        assertThat(levelQueries.getAllValues().get(0).getQueryObject().toJson()).contains("[3]");
        assertThat(levelQueries.getAllValues().get(1).getQueryObject().toJson()).contains("[5]");
        Document set = commit.getValue().getUpdateObject().get("$set", Document.class);
        assertThat(set).containsEntry("parentId", 100).containsEntry("level", 2);

        assertThat(r.isMoved()).isTrue();
        assertThat(r.getPlan().getSubtreeSize()).isEqualTo(2);
        assertThat(r.getPlan().getOldLevel()).isEqualTo(3);
        assertThat(r.getPlan().getNewLevel()).isEqualTo(2);
        assertThat(r.getPlan().isRequiresConfirmation()).isFalse();
        assertThat(r.getPlan().getWarnings()).contains(PFLAdminCategoryServiceImpl.ITEM_COUNT_WARNING);
        verify(mongoTemplate, never()).bulkOps(any(BulkOperations.BulkMode.class), eq(PFLProductDAO.class));
    }

    @Test
    void update_dryRun_writesNothing() {
        stubCounts(5, 1);

        PFLAdminCategoryUpdateResult r = service.update(3,
            PFLAdminCategoryUpdateRequest.builder().parentId(100).nameCs("Přesunutá").build(), true);

        assertThat(r.isMoved()).isFalse();
        assertThat(r.getPlan().isDryRun()).isTrue();
        assertThat(r.getPlan().isRequiresConfirmation()).isTrue();
        assertThat(r.getPlan().getAffectedProducts()).isEqualTo(5);
        assertThat(r.getPlan().getAffectedArchivedProducts()).isEqualTo(1);
        assertThat(r.getCategory().getParentId()).isEqualTo(100);
        assertThat(r.getCategory().getNameCs()).isEqualTo("Přesunutá");
        verify(mongoTemplate, never()).updateFirst(any(Query.class), any(UpdateDefinition.class), any(Class.class));
        verify(mongoTemplate, never()).updateMulti(any(Query.class), any(UpdateDefinition.class), any(Class.class));
        verify(mongoTemplate, never()).bulkOps(any(BulkOperations.BulkMode.class), any(Class.class));
        verify(mongoTemplate, never()).find(any(Query.class), any(Class.class));
    }

    @Test
    void update_dryRun_tooLarge_returnsWarningInsteadOf409() {
        stubCounts(2500, 0);
        PFLAdminCategoryUpdateResult r = service.update(3,
            PFLAdminCategoryUpdateRequest.builder().parentId(100).confirmProductMove(true).build(), true);
        assertThat(r.getPlan().getWarnings()).anyMatch(w -> w.contains("omezen na 2000"));
    }

    @Test
    void update_moveWithProductsWithoutConfirmation_409() {
        stubCounts(3, 0);
        assertThatThrownBy(() -> service.update(3, PFLAdminCategoryUpdateRequest.builder().parentId(100).build(), false))
            .isInstanceOf(PFLCategoryConflictException.class)
            .satisfies(t -> assertThat(code(t)).isEqualTo("CATEGORY_MOVE_NEEDS_CONFIRMATION"));
        verify(mongoTemplate, never()).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(PFLCategoryDAO.class));
    }

    @Test
    void update_moveTooLarge_409() {
        stubCounts(1500, 600);
        assertThatThrownBy(() -> service.update(3,
            PFLAdminCategoryUpdateRequest.builder().parentId(100).confirmProductMove(true).build(), false))
            .isInstanceOf(PFLCategoryConflictException.class)
            .satisfies(t -> assertThat(code(t)).isEqualTo("CATEGORY_MOVE_TOO_LARGE"))
            .satisfies(t -> assertThat(((PFLCategoryConflictException) t).getExtra()).containsEntry("affectedProducts", 1500L));
    }

    @Test
    void update_countFails_409CheckFailed() {
        when(mongoTemplate.count(any(Query.class), eq(PFLProductDAO.class)))
            .thenThrow(new DataAccessResourceFailureException("timeout"));
        assertThatThrownBy(() -> service.update(3,
            PFLAdminCategoryUpdateRequest.builder().parentId(100).confirmProductMove(true).build(), false))
            .satisfies(t -> assertThat(code(t)).isEqualTo("CATEGORY_CHECK_FAILED"));
    }

    private BulkOperations stubProductBatch(List<PFLProductDAO> products, int matched) {
        stubCounts(products.size(), 0);
        when(mongoTemplate.find(any(Query.class), eq(PFLProductDAO.class))).thenReturn(products);
        lenient().when(mongoTemplate.find(any(Query.class), eq(PFLArchivedProductDAO.class))).thenReturn(List.of());
        BulkOperations ops = mock(BulkOperations.class);
        BulkWriteResult result = mock(BulkWriteResult.class);
        when(result.getMatchedCount()).thenReturn(matched);
        when(ops.execute()).thenReturn(result);
        when(mongoTemplate.bulkOps(any(BulkOperations.BulkMode.class), eq(PFLProductDAO.class))).thenReturn(ops);
        return ops;
    }

    @Test
    void update_moveWithProducts_rewritesOnlyCategoryIds() {
        PFLProductDAO p = PFLProductDAO.builder().id("a1").categoryId(5).categoryIds(List.of(5, 3, 2, 1, 4)).build();
        PFLProductDAO untouched = PFLProductDAO.builder().id("a2").categoryId(5).categoryIds(List.of(5, 3, 100)).build();
        BulkOperations ops = stubProductBatch(List.of(p, untouched), 1);

        service.update(3, PFLAdminCategoryUpdateRequest.builder().parentId(100).confirmProductMove(true).build(), false);

        ArgumentCaptor<Query> q = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<org.springframework.data.mongodb.core.query.Update> u =
            ArgumentCaptor.forClass(org.springframework.data.mongodb.core.query.Update.class);
        verify(ops, times(1)).updateOne(q.capture(), u.capture());
        Document filter = q.getValue().getQueryObject();
        assertThat(filter.get("_id")).isEqualTo("a1");
        assertThat(filter.get("categoryIds")).isEqualTo(List.of(5, 3, 2, 1, 4));
        Document set = u.getValue().getUpdateObject().get("$set", Document.class);
        assertThat(set.keySet()).containsExactly("categoryIds");
        assertThat(set.get("categoryIds")).isEqualTo(List.of(5, 3, 100, 4, 2, 1));

        // dotaz na produkty: categoryIds ∋ 3, projekce jen _id/categoryId/categoryIds
        ArgumentCaptor<Query> fq = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(fq.capture(), eq(PFLProductDAO.class));
        assertThat(fq.getValue().getQueryObject().get("categoryIds")).isEqualTo(3);
        assertThat(fq.getValue().getFieldsObject().keySet()).containsExactlyInAnyOrder("_id", "categoryId", "categoryIds");

        verify(mongoTemplate, never()).save(any());
        lastCategoryUpdate(); // commit proběhl
    }

    @Test
    void update_bulkMatchedLess_409Changed_andParentNotCommitted() {
        PFLProductDAO p = PFLProductDAO.builder().id("a1").categoryId(5).categoryIds(List.of(5, 3, 2, 1)).build();
        stubProductBatch(List.of(p), 0);

        assertThatThrownBy(() -> service.update(3,
            PFLAdminCategoryUpdateRequest.builder().parentId(100).confirmProductMove(true).build(), false))
            .satisfies(t -> assertThat(code(t)).isEqualTo("CATEGORY_CHANGED"));
        verify(mongoTemplate, never()).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(PFLCategoryDAO.class));
        verify(mongoTemplate, never()).updateMulti(any(Query.class), any(UpdateDefinition.class), eq(PFLCategoryDAO.class));
        verify(mongoTemplate, never()).save(any());
    }

    // ─── delete ───────────────────────────────────────────────────────────────

    @Test
    void delete_withChildren_409InUse() {
        stubCounts(0, 0);
        when(categoryRepository.countByParentId(3)).thenReturn(1L);

        assertThatThrownBy(() -> service.delete(3))
            .satisfies(t -> {
                PFLCategoryConflictException ex = (PFLCategoryConflictException) t;
                assertThat(ex.getCode()).isEqualTo("CATEGORY_IN_USE");
                assertThat(ex.getExtra()).containsEntry("childCount", 1L);
                assertThat(ex.getDetail()).contains("1 podkategorií");
            });
        verify(mongoTemplate, never()).remove(any(Query.class), eq(PFLCategoryDAO.class));
    }

    @Test
    void delete_withProducts_409() {
        stubCounts(2, 0);
        assertThatThrownBy(() -> service.delete(4))
            .satisfies(t -> assertThat(((PFLCategoryConflictException) t).getExtra()).containsEntry("productCount", 2L));
        verify(mongoTemplate, never()).remove(any(Query.class), eq(PFLCategoryDAO.class));
    }

    @Test
    void delete_onlyArchived_409() {
        stubCounts(0, 1);
        assertThatThrownBy(() -> service.delete(4))
            .satisfies(t -> {
                PFLCategoryConflictException ex = (PFLCategoryConflictException) t;
                assertThat(ex.getCode()).isEqualTo("CATEGORY_IN_USE");
                assertThat(ex.getExtra()).containsEntry("archivedProductCount", 1L);
                assertThat(ex.getDetail()).contains("archivovaným");
            });
        verify(mongoTemplate, never()).remove(any(Query.class), eq(PFLCategoryDAO.class));
    }

    @Test
    void delete_root_409Protected() {
        assertThatThrownBy(() -> service.delete(1))
            .satisfies(t -> assertThat(code(t)).isEqualTo("CATEGORY_PROTECTED"));
        verify(mongoTemplate, never()).remove(any(Query.class), eq(PFLCategoryDAO.class));
    }

    @Test
    void delete_countFails_409CheckFailed_noRemove() {
        when(mongoTemplate.count(any(Query.class), eq(PFLProductDAO.class)))
            .thenThrow(new DataAccessResourceFailureException("timeout"));
        assertThatThrownBy(() -> service.delete(4))
            .satisfies(t -> assertThat(code(t)).isEqualTo("CATEGORY_CHECK_FAILED"));
        verify(mongoTemplate, never()).remove(any(Query.class), eq(PFLCategoryDAO.class));
    }

    @Test
    void delete_missing_404() {
        assertThatThrownBy(() -> service.delete(999))
            .isInstanceOf(PFLNotFoundException.class).hasMessage("Category not found: 999");
    }

    @Test
    void delete_clean_removesOnce() {
        stubCounts(0, 0);
        service.delete(4);
        ArgumentCaptor<Query> q = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate, times(1)).remove(q.capture(), eq(PFLCategoryDAO.class));
        assertThat(q.getValue().getQueryObject().get("_id")).isEqualTo(4);
        verify(categoryRepository).existsByParentId(4);
        // pflProducts: categoryIds ∋ 4 a při nule ještě categoryId == 4
        verify(mongoTemplate, times(2)).count(any(Query.class), eq(PFLProductDAO.class));
    }

    // ─── get ──────────────────────────────────────────────────────────────────

    @Test
    void get_returnsPathCountsAndBlockers() {
        stubCounts(0, 0);
        PFLAdminCategoryDTO dto = service.get(5);
        assertThat(dto.getPath()).extracting("id").containsExactly(1, 2, 3);
        assertThat(dto.getCanDelete()).isTrue();
        assertThat(dto.getDeleteBlockers()).isEmpty();

        PFLAdminCategoryDTO d3 = service.get(3);
        assertThat(d3.getChildCount()).isEqualTo(1);
        assertThat(d3.getCanDelete()).isFalse();
    }

    @Test
    void get_countFails_nullAndCannotDelete() {
        when(mongoTemplate.count(any(Query.class), eq(PFLProductDAO.class)))
            .thenThrow(new DataAccessResourceFailureException("timeout"));
        lenient().when(mongoTemplate.count(any(Query.class), eq(PFLArchivedProductDAO.class))).thenReturn(0L);
        PFLAdminCategoryDTO dto = service.get(5);
        assertThat(dto.getProductCount()).isNull();
        assertThat(dto.getCanDelete()).isFalse();
        assertThat(dto.getDeleteBlockers()).contains("Počet použití se nepodařilo ověřit.");
    }

    @Test
    void list_sortedWithChildCount() {
        var list = service.list();
        assertThat(list.getTotal()).isEqualTo(7);
        assertThat(list.getItems()).extracting(PFLAdminCategoryDTO::getId).containsExactly(1, 2, 3, 4, 5, 100, 101);
        assertThat(list.getItems().get(1).getChildCount()).isEqualTo(2);
        assertThat(list.getItems().get(0).getPath()).isNull();
    }

    // ─── recount ──────────────────────────────────────────────────────────────

    @Test
    void recount_preview_doesNotWrite_andCountsOnlyForSale() {
        stubCounts(42, 0);
        PFLAdminCategoryRecountResult r = service.recount(5, new PFLAdminCategoryRecountRequest(false, false));

        assertThat(r.isApplied()).isFalse();
        assertThat(r.getItems()).singleElement().satisfies(i -> {
            assertThat(i.getId()).isEqualTo(5);
            assertThat(i.getOldItemCount()).isEqualTo(7);
            assertThat(i.getNewItemCount()).isEqualTo(42L);
        });
        ArgumentCaptor<Query> q = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).count(q.capture(), eq(PFLProductDAO.class));
        Document query = q.getValue().getQueryObject();
        assertThat(query.get("categoryIds")).isEqualTo(5);
        assertThat(query.get("adminStatus")).isEqualTo("FOR_SALE");
        assertThat(query.get("stock", Document.class).get("$gt")).isEqualTo(0);
        verify(mongoTemplate, never()).updateFirst(any(Query.class), any(UpdateDefinition.class), any(Class.class));
    }

    @Test
    void recount_includeAncestors_returnsChain_andApplyWrites() {
        stubCounts(3, 0);
        PFLAdminCategoryRecountResult r = service.recount(5, new PFLAdminCategoryRecountRequest(true, true));

        assertThat(r.isApplied()).isTrue();
        assertThat(r.getItems()).extracting(PFLAdminCategoryRecountResult.Item::getId).containsExactly(5, 3, 2, 1);
        ArgumentCaptor<UpdateDefinition> u = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongoTemplate, times(4)).updateFirst(any(Query.class), u.capture(), eq(PFLCategoryDAO.class));
        assertThat(u.getAllValues()).allSatisfy(x ->
            assertThat(x.getUpdateObject().get("$set", Document.class)).containsOnlyKeys("itemCount").containsEntry("itemCount", 3));
    }

    @Test
    void recount_nullBody_isPreview() {
        stubCounts(1, 0);
        assertThat(service.recount(4, null).isApplied()).isFalse();
    }
}
