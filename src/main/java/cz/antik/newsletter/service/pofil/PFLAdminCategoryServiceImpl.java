package cz.antik.newsletter.service.pofil;

import com.mongodb.MongoException;
import com.mongodb.bulk.BulkWriteResult;
import com.mongodb.client.result.DeleteResult;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;

import cz.antik.newsletter.model.pofil.dao.PFLArchivedProductDAO;
import cz.antik.newsletter.model.pofil.dao.PFLCategoryDAO;
import cz.antik.newsletter.model.pofil.dao.PFLCounterDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryCreateRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryListDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryMovePlan;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRecountRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRecountResult;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRefDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryUpdateRequest;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryUpdateResult;
import cz.antik.newsletter.repository.pofil.PFLCategoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import static cz.antik.newsletter.service.pofil.PFLCategoryConflictException.CATEGORY_CHANGED;
import static cz.antik.newsletter.service.pofil.PFLCategoryConflictException.CATEGORY_CHECK_FAILED;
import static cz.antik.newsletter.service.pofil.PFLCategoryConflictException.CATEGORY_IN_USE;
import static cz.antik.newsletter.service.pofil.PFLCategoryConflictException.CATEGORY_MOVE_NEEDS_CONFIRMATION;
import static cz.antik.newsletter.service.pofil.PFLCategoryConflictException.CATEGORY_MOVE_TOO_LARGE;
import static cz.antik.newsletter.service.pofil.PFLCategoryConflictException.CATEGORY_PROTECTED;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/**
 * Admin správa pofil kategorií: výpis, detail, založení, úprava (přejmenování, slug, přesun), bezpečné
 * smazání a přepočet {@code itemCount}.
 *
 * <p>Zásady: strom se čte vždy celý a čerstvý (žádná cache mezi požadavky); zápisy jen přes
 * {@link Update} ($set/$unset), nikdy {@code save()} celého dokumentu; u produktů se při přesunu mění
 * výhradně {@code categoryIds}. Přesun je řada idempotentních kroků (produkty → archiv → úrovně podstromu →
 * nakonec {@code parentId}), takže se dá po chybě bezpečně zopakovat. Žádné transakce.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PFLAdminCategoryServiceImpl implements PFLAdminCategoryService {

    static final int MAX_LEVEL = 10;
    static final int MOVE_MAX_AFFECTED = 2000;
    static final Duration COUNT_MAX_TIME = Duration.ofSeconds(15);
    static final Duration RECOUNT_MAX_TIME = Duration.ofSeconds(20);
    /**
     * itemCount = jen to, co web opravdu nabízí (FOR_SALE a stock &gt; 0). Legacy hodnoty mohly počítat i prodané
     * kusy – po přepočtu proto mohou klesnout.
     */
    static final boolean ITEM_COUNT_ONLY_FOR_SALE = true;
    static final String COUNTER_ID = "pflCategory-id";
    static final int NAME_MAX = 100;
    static final int BATCH_SIZE = 500;
    static final int INSERT_ATTEMPTS = 5;

    static final String NO_CHANGE = "Žádná změna k uložení.";
    static final String ITEM_COUNT_WARNING =
        "Počty produktů (itemCount) se nepřepočítávají – u původního i nového rodiče je případně přepočítejte.";

    private final MongoTemplate mongoTemplate;
    private final PFLCategoryRepository categoryRepository;

    // ─── Výpis / detail ────────────────────────────────────────────────────────

    @Override
    public PFLAdminCategoryListDTO list() {
        PFLCategoryTree tree = loadTree();
        List<PFLAdminCategoryDTO> items = tree.byId().values().stream()
            .sorted(Comparator.comparing(PFLCategoryDAO::getId))
            .map(c -> toDto(c, tree.childrenOf(c.getId()).size()))
            .toList();
        return PFLAdminCategoryListDTO.builder().items(items).total(items.size()).build();
    }

    @Override
    public PFLAdminCategoryDTO get(Integer id) {
        PFLCategoryTree tree = loadTree();
        PFLCategoryDAO c = require(tree, id);
        int childCount = tree.childrenOf(id).size();
        PFLAdminCategoryDTO dto = toDto(c, childCount);

        List<Integer> ancestors = new ArrayList<>(tree.ancestorsOf(id));
        java.util.Collections.reverse(ancestors);
        dto.setPath(ancestors.stream()
            .map(a -> PFLAdminCategoryRefDTO.builder().id(a).nameCs(tree.get(a).map(PFLCategoryDAO::getNameCs).orElse(null)).build())
            .toList());

        Long productCount = null;
        Long archivedCount = null;
        try {
            productCount = countProducts(id);
        } catch (DataAccessException | MongoException ex) {
            log.warn("pofil admin category {}: počet produktů se nepodařilo zjistit: {}", id, ex.toString());
        }
        try {
            archivedCount = countArchived(where("categoryId").is(id), id);
        } catch (DataAccessException | MongoException ex) {
            log.warn("pofil admin category {}: počet archivovaných produktů se nepodařilo zjistit: {}", id, ex.toString());
        }
        List<String> blockers = deleteBlockers(c.getParentId() == null, childCount, productCount, archivedCount);
        dto.setProductCount(productCount);
        dto.setArchivedProductCount(archivedCount);
        dto.setDeleteBlockers(blockers);
        dto.setCanDelete(blockers.isEmpty());
        return dto;
    }

    // ─── Založení ──────────────────────────────────────────────────────────────

    @Override
    public PFLAdminCategoryDTO create(PFLAdminCategoryCreateRequest req) {
        PFLCategoryTree tree = loadTree();
        String nameCs = requireName(req.getNameCs());
        Integer parentId = req.getParentId();
        int level = 1;
        if (parentId != null) {
            PFLCategoryDAO parent = tree.get(parentId)
                .orElseThrow(() -> new IllegalArgumentException("Nadřazená kategorie #" + parentId + " neexistuje."));
            level = levelOf(parent, tree) + 1;
            if (level > MAX_LEVEL) {
                throw new IllegalArgumentException("Kategorie by byla v úrovni " + level + "; maximum je " + MAX_LEVEL + ".");
            }
        }
        checkSiblingDuplicate(tree, parentId, nameCs, null);

        String manualSlug = trimToNull(req.getSlug());
        if (manualSlug != null) {
            validateManualSlug(manualSlug, null);
        }
        String autoSlug = PFLCategorySlugs.slugify(nameCs);
        boolean autoTaken = manualSlug == null && !categoryRepository.findAllBySlug(autoSlug).isEmpty();

        long next = nextId();
        for (int attempt = 1; attempt <= INSERT_ATTEMPTS; attempt++) {
            int id = Math.toIntExact(next);
            PFLCategoryDAO dao = PFLCategoryDAO.builder()
                .id(id)
                .nameCs(nameCs)
                .nameEn(optionalName(req.getNameEn()))
                .nameDe(optionalName(req.getNameDe()))
                .nameFr(optionalName(req.getNameFr()))
                .slug(manualSlug != null ? manualSlug : (autoTaken ? autoSlug + "-" + id : autoSlug))
                .level(level)
                .parentId(parentId)
                .itemCount(0)
                .build();
            try {
                mongoTemplate.insert(dao);
            } catch (DuplicateKeyException ex) {
                log.warn("pofil admin category create: id {} už existuje (pokus {}/{})", id, attempt, INSERT_ATTEMPTS);
                next = Math.max(nextId(), id + 1L);
                continue;
            }
            // Counter drží „high-water mark“, aby se ID smazané kategorie nikdy znovu nepoužilo.
            mongoTemplate.upsert(query(where("_id").is(COUNTER_ID)), new Update().max("seq", (long) id), PFLCounterDAO.class);
            log.info("pofil admin category create id={} parentId={} by={}", id, parentId, currentUser());
            return toDto(dao, 0);
        }
        throw new IllegalStateException("Nepodařilo se přidělit ID nové kategorie. Zkuste to znovu.");
    }

    /** max(max(_id), pflCounters["pflCategory-id"].seq) + 1. */
    long nextId() {
        Query top = new Query().with(Sort.by(Sort.Direction.DESC, "_id")).limit(1);
        PFLCategoryDAO last = mongoTemplate.findOne(top, PFLCategoryDAO.class);
        PFLCounterDAO counter = mongoTemplate.findById(COUNTER_ID, PFLCounterDAO.class);
        long max = Math.max(last != null && last.getId() != null ? last.getId() : 0L,
            counter != null && counter.getSeq() != null ? counter.getSeq() : 0L);
        return max + 1;
    }

    // ─── Úprava / přesun ───────────────────────────────────────────────────────

    @Override
    public PFLAdminCategoryUpdateResult update(Integer id, PFLAdminCategoryUpdateRequest req, boolean dryRun) {
        PFLCategoryTree tree = loadTree();
        PFLCategoryDAO c = require(tree, id);

        // 1) Jen skutečné změny.
        Map<String, Object> sets = new LinkedHashMap<>();
        List<String> unsets = new ArrayList<>();
        String newNameCs = null;
        if (req.getNameCs() != null) {
            String t = requireName(req.getNameCs());
            if (!t.equals(c.getNameCs())) {
                sets.put("nameCs", t);
                newNameCs = t;
            }
        }
        optionalNameChange("nameEn", req.getNameEn(), c.getNameEn(), sets, unsets);
        optionalNameChange("nameDe", req.getNameDe(), c.getNameDe(), sets, unsets);
        optionalNameChange("nameFr", req.getNameFr(), c.getNameFr(), sets, unsets);
        String newSlug = trimToNull(req.getSlug());
        if (newSlug != null && newSlug.equals(c.getSlug())) {
            newSlug = null;
        }
        Integer newParent = req.getParentId() != null && !req.getParentId().equals(c.getParentId())
            ? req.getParentId() : null;
        if (sets.isEmpty() && unsets.isEmpty() && newSlug == null && newParent == null) {
            throw new IllegalArgumentException(NO_CHANGE);
        }

        // 2) Kořen: jen jména.
        boolean root = c.getParentId() == null;
        if (root && newSlug != null) {
            throw new IllegalArgumentException("Slug hlavní kategorie nelze měnit.");
        }
        if (root && newParent != null) {
            throw new IllegalArgumentException("Hlavní kategorii nelze přesunout.");
        }

        // 3) Přesun: cíl, cyklus, hloubka.
        int oldLevel = levelOf(c, tree);
        int newLevel = oldLevel;
        Map<Integer, Integer> subtree = null;
        if (newParent != null) {
            Integer target = newParent;
            PFLCategoryDAO parent = tree.get(target)
                .orElseThrow(() -> new IllegalArgumentException("Cílová kategorie #" + target + " neexistuje."));
            if (target.equals(id) || tree.isDescendant(target, id)) {
                throw new IllegalArgumentException("Kategorii nelze přesunout do její vlastní podkategorie.");
            }
            newLevel = levelOf(parent, tree) + 1;
            subtree = tree.subtreeWithDepth(id);
            int maxDepth = subtree.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            if (newLevel + maxDepth > MAX_LEVEL) {
                throw new IllegalArgumentException("Po přesunu by strom sahal do úrovně " + (newLevel + maxDepth)
                    + "; maximum je " + MAX_LEVEL + ".");
            }
        }
        if (newNameCs != null || newParent != null) {
            checkSiblingDuplicate(tree, newParent != null ? newParent : c.getParentId(),
                newNameCs != null ? newNameCs : c.getNameCs(), id);
        }
        if (newSlug != null) {
            validateManualSlug(newSlug, id);
        }

        // 4) Dopad na produkty.
        PFLAdminCategoryMovePlan plan = null;
        if (newParent != null) {
            List<Integer> subtreeIds = new ArrayList<>(subtree.keySet());
            long affectedProducts;
            long affectedArchived;
            try {
                affectedProducts = countProducts(id);
                affectedArchived = countArchived(where("categoryId").in(subtreeIds), id);
            } catch (DataAccessException | MongoException ex) {
                log.warn("pofil admin category {}: kontrola dopadu přesunu selhala: {}", id, ex.toString());
                throw new PFLCategoryConflictException(CATEGORY_CHECK_FAILED,
                    "Nepodařilo se ověřit počet dotčených produktů. Zkuste to znovu.");
            }
            long total = affectedProducts + affectedArchived;
            List<String> warnings = new ArrayList<>();
            warnings.add(ITEM_COUNT_WARNING);
            boolean needsConfirmation = total > 0 && !Boolean.TRUE.equals(req.getConfirmProductMove());
            Map<String, Object> extra = new LinkedHashMap<>();
            extra.put("affectedProducts", affectedProducts);
            extra.put("affectedArchivedProducts", affectedArchived);
            if (total > MOVE_MAX_AFFECTED) {
                String msg = "Kategorie má " + total + " produktů; přesun je omezen na " + MOVE_MAX_AFFECTED
                    + ". Nejprve produkty přeřaďte po částech.";
                if (!dryRun) {
                    throw new PFLCategoryConflictException(CATEGORY_MOVE_TOO_LARGE, msg, extra);
                }
                warnings.add(msg);
            }
            if (needsConfirmation && !dryRun) {
                throw new PFLCategoryConflictException(CATEGORY_MOVE_NEEDS_CONFIRMATION,
                    "Přesun přepíše kategorie u " + total + " produktů. Potvrďte přesun (confirmProductMove).", extra);
            }
            plan = PFLAdminCategoryMovePlan.builder()
                .dryRun(dryRun)
                .fromParentId(c.getParentId())
                .toParentId(newParent)
                .oldLevel(oldLevel)
                .newLevel(newLevel)
                .subtreeSize(subtree.size())
                .affectedProducts(affectedProducts)
                .affectedArchivedProducts(affectedArchived)
                .requiresConfirmation(needsConfirmation)
                .warnings(warnings)
                .build();
        }

        if (dryRun) {
            PFLAdminCategoryDTO preview = toDto(c, tree.childrenOf(id).size());
            applyPreview(preview, sets, unsets, newSlug, newParent, newLevel);
            return PFLAdminCategoryUpdateResult.builder().category(preview).moved(false).plan(plan).build();
        }

        // 5) Zápis – každý krok idempotentní; parentId až úplně nakonec.
        Update commit = new Update();
        sets.forEach(commit::set);
        unsets.forEach(commit::unset);
        if (newSlug != null) {
            commit.set("slug", newSlug);
        }
        if (newParent != null) {
            Integer target = newParent;
            Function<Integer, Integer> oldParents = tree::parentOf;
            Function<Integer, Integer> newParents = cid -> id.equals(cid) ? target : tree.parentOf(cid);
            List<Integer> subtreeIds = new ArrayList<>(subtree.keySet());

            rewriteCategoryIds(PFLProductDAO.class, where("categoryIds").is(id),
                PFLProductDAO::getId, PFLProductDAO::getCategoryId, PFLProductDAO::getCategoryIds, oldParents, newParents);
            rewriteCategoryIds(PFLArchivedProductDAO.class, archivedCriteria(where("categoryId").in(subtreeIds), id),
                PFLArchivedProductDAO::getId, PFLArchivedProductDAO::getCategoryId, PFLArchivedProductDAO::getCategoryIds,
                oldParents, newParents);

            TreeMap<Integer, List<Integer>> byDepth = new TreeMap<>();
            subtree.forEach((cid, depth) -> byDepth.computeIfAbsent(depth, k -> new ArrayList<>()).add(cid));
            for (Map.Entry<Integer, List<Integer>> e : byDepth.entrySet()) {
                mongoTemplate.updateMulti(query(where("_id").in(e.getValue())),
                    new Update().set("level", newLevel + e.getKey()), PFLCategoryDAO.class);
            }
            commit.set("parentId", newParent).set("level", newLevel);
        }
        mongoTemplate.updateFirst(query(where("_id").is(id)), commit, PFLCategoryDAO.class);

        List<String> fields = new ArrayList<>(sets.keySet());
        fields.addAll(unsets);
        if (newSlug != null) {
            fields.add("slug");
        }
        if (newParent != null) {
            fields.add("parentId");
        }
        log.info("pofil admin category update id={} fields={} by={}", id, fields, currentUser());

        PFLAdminCategoryDTO updated = categoryRepository.findById(id)
            .map(dao -> toDto(dao, tree.childrenOf(id).size()))
            .orElseGet(() -> {
                PFLAdminCategoryDTO p = toDto(c, tree.childrenOf(id).size());
                applyPreview(p, sets, unsets, null, null, 0);
                return p;
            });
        return PFLAdminCategoryUpdateResult.builder().category(updated).moved(newParent != null).plan(plan).build();
    }

    /**
     * Přepíše {@code categoryIds} dotčených dokumentů po dávkách (stránkování podle _id, ne skip). Zápis
     * {@code updateOne(_id AND categoryIds = původní)} → při souběžné změně produktu {@code CATEGORY_CHANGED}.
     */
    private <T> void rewriteCategoryIds(Class<T> type, Criteria affected, Function<T, String> idOf,
                                        Function<T, Integer> mainOf, Function<T, List<Integer>> idsOf,
                                        Function<Integer, Integer> oldParents, Function<Integer, Integer> newParents) {
        String lastId = null;
        while (true) {
            Criteria criteria = lastId == null ? affected : new Criteria().andOperator(affected, where("_id").gt(lastId));
            Query q = new Query(criteria).with(Sort.by(Sort.Direction.ASC, "_id")).limit(BATCH_SIZE);
            q.fields().include("_id").include("categoryId").include("categoryIds");
            List<T> batch = mongoTemplate.find(q, type);
            if (batch.isEmpty()) {
                return;
            }
            BulkOperations ops = null;
            int expected = 0;
            for (T doc : batch) {
                List<Integer> stored = idsOf.apply(doc);
                List<Integer> next = PFLCategoryTree.recomputeCategoryIds(stored, mainOf.apply(doc), oldParents, newParents);
                if (next.equals(stored)) {
                    continue;
                }
                if (ops == null) {
                    ops = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, type);
                }
                ops.updateOne(query(where("_id").is(idOf.apply(doc)).and("categoryIds").is(stored)),
                    new Update().set("categoryIds", next));
                expected++;
            }
            if (ops != null) {
                BulkWriteResult result = ops.execute();
                if (result.getMatchedCount() < expected) {
                    log.warn("pofil admin category move: {} matched {}/{}", type.getSimpleName(), result.getMatchedCount(), expected);
                    throw new PFLCategoryConflictException(CATEGORY_CHANGED, "Produkty se mezitím změnily. Zopakujte přesun.");
                }
            }
            if (batch.size() < BATCH_SIZE) {
                return;
            }
            lastId = idOf.apply(batch.get(batch.size() - 1));
        }
    }

    // ─── Smazání ───────────────────────────────────────────────────────────────

    @Override
    public void delete(Integer id) {
        PFLCategoryDAO c = categoryRepository.findById(id)
            .orElseThrow(() -> new PFLNotFoundException("Category not found: " + id));
        if (c.getParentId() == null) {
            throw new PFLCategoryConflictException(CATEGORY_PROTECTED, "Hlavní (kořenovou) kategorii nelze smazat.");
        }
        long childCount;
        long productCount;
        long archivedCount;
        try {
            childCount = categoryRepository.countByParentId(id);
            productCount = countProducts(id);
            if (productCount == 0) {
                // collscan – zachytí případnou nekonzistenci categoryId vs categoryIds
                productCount = mongoTemplate.count(query(where("categoryId").is(id)).maxTime(COUNT_MAX_TIME), PFLProductDAO.class);
            }
            archivedCount = countArchived(where("categoryId").is(id), id);
        } catch (DataAccessException | MongoException ex) {
            log.warn("pofil admin category delete {}: kontrola použití selhala: {}", id, ex.toString());
            throw checkFailed();
        }
        List<String> reasons = deleteBlockers(false, childCount, productCount, archivedCount);
        if (!reasons.isEmpty()) {
            throw inUse(reasons, childCount, productCount, archivedCount);
        }
        try {
            if (categoryRepository.existsByParentId(id)) {
                long now = categoryRepository.countByParentId(id);
                throw inUse(deleteBlockers(false, now, 0L, 0L), now, 0, 0);
            }
        } catch (DataAccessException | MongoException ex) {
            throw checkFailed();
        }
        DeleteResult result = mongoTemplate.remove(query(where("_id").is(id)), PFLCategoryDAO.class);
        if (result.getDeletedCount() == 0) {
            throw new PFLNotFoundException("Category not found: " + id);
        }
        log.info("pofil admin category delete id={} by={}", id, currentUser());
    }

    private static PFLCategoryConflictException checkFailed() {
        return new PFLCategoryConflictException(CATEGORY_CHECK_FAILED,
            "Nepodařilo se ověřit, zda je kategorie používána. Zkuste to znovu.");
    }

    private static PFLCategoryConflictException inUse(List<String> reasons, long children, long products, long archived) {
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("childCount", children);
        extra.put("productCount", products);
        extra.put("archivedProductCount", archived);
        return new PFLCategoryConflictException(CATEGORY_IN_USE, String.join(" ", reasons), extra);
    }

    // ─── Přepočet itemCount ────────────────────────────────────────────────────

    /**
     * Legacy {@code itemCount} není součet dětí a nikdy se nepřepočítával; web skrývá kategorie s
     * {@code itemCount ≤ 0} (nová kategorie je tedy neviditelná, dokud se nepřepočítá). Každá kategorie
     * dostane svůj vlastní počet. Nejdřív se spočítá vše, teprve pak se zapisuje (žádný částečný zápis).
     */
    @Override
    public PFLAdminCategoryRecountResult recount(Integer id, PFLAdminCategoryRecountRequest request) {
        PFLAdminCategoryRecountRequest req = request != null ? request : new PFLAdminCategoryRecountRequest();
        PFLCategoryTree tree = loadTree();
        require(tree, id);
        List<Integer> ids = new ArrayList<>();
        ids.add(id);
        if (req.isIncludeAncestors()) {
            ids.addAll(tree.ancestorsOf(id));
        }
        List<PFLAdminCategoryRecountResult.Item> items = new ArrayList<>();
        for (Integer cid : ids) {
            Criteria crit = where("categoryIds").is(cid);
            if (ITEM_COUNT_ONLY_FOR_SALE) {
                crit = crit.and("adminStatus").is("FOR_SALE").and("stock").gt(0);
            }
            long n;
            try {
                n = mongoTemplate.count(query(crit).maxTime(RECOUNT_MAX_TIME), PFLProductDAO.class);
            } catch (DataAccessException | MongoException ex) {
                log.warn("pofil admin category recount {}: {}", cid, ex.toString());
                throw new PFLCategoryConflictException(CATEGORY_CHECK_FAILED,
                    "Přepočet kategorie #" + cid + " se nepodařilo dokončit (limit "
                        + RECOUNT_MAX_TIME.toSeconds() + " s). Zkuste přepočítat jen samotnou kategorii.");
            }
            PFLCategoryDAO c = tree.get(cid).orElse(null);
            items.add(PFLAdminCategoryRecountResult.Item.builder()
                .id(cid)
                .nameCs(c != null ? c.getNameCs() : null)
                .oldItemCount(c != null ? c.getItemCount() : null)
                .newItemCount(n)
                .build());
        }
        if (req.isApply()) {
            for (PFLAdminCategoryRecountResult.Item item : items) {
                mongoTemplate.updateFirst(query(where("_id").is(item.getId())),
                    new Update().set("itemCount", Math.toIntExact(item.getNewItemCount())), PFLCategoryDAO.class);
            }
            log.info("pofil admin category recount ids={} by={}", ids, currentUser());
        }
        return PFLAdminCategoryRecountResult.builder().applied(req.isApply()).items(items).build();
    }

    // ─── Pomocné ───────────────────────────────────────────────────────────────

    private PFLCategoryTree loadTree() {
        return new PFLCategoryTree(categoryRepository.findAll());
    }

    private static PFLCategoryDAO require(PFLCategoryTree tree, Integer id) {
        return tree.get(id).orElseThrow(() -> new PFLNotFoundException("Category not found: " + id));
    }

    private static int levelOf(PFLCategoryDAO c, PFLCategoryTree tree) {
        return c.getLevel() != null ? c.getLevel() : tree.ancestorsOf(c.getId()).size() + 1;
    }

    /** pflProducts s categoryIds ∋ id (indexované přes pfl_sort_cat_status_*). */
    private long countProducts(Integer id) {
        return mongoTemplate.count(query(where("categoryIds").is(id)).maxTime(COUNT_MAX_TIME), PFLProductDAO.class);
    }

    /** pflArchivedProducts nemá index na kategorie → collscan s maxTime. */
    private long countArchived(Criteria categoryIdCriteria, Integer id) {
        return mongoTemplate.count(new Query(archivedCriteria(categoryIdCriteria, id)).maxTime(COUNT_MAX_TIME),
            PFLArchivedProductDAO.class);
    }

    private static Criteria archivedCriteria(Criteria categoryIdCriteria, Integer id) {
        return new Criteria().orOperator(where("categoryIds").is(id), categoryIdCriteria);
    }

    static List<String> deleteBlockers(boolean root, long childCount, Long productCount, Long archivedCount) {
        List<String> r = new ArrayList<>();
        if (root) {
            r.add("Hlavní (kořenovou) kategorii nelze smazat.");
        }
        if (childCount > 0) {
            r.add("Kategorie obsahuje " + childCount + " podkategorií. Nejdřív je smažte nebo přesuňte.");
        }
        if (productCount != null && productCount > 0) {
            r.add("Kategorie je přiřazena " + productCount + " produktům (všechny stavy včetně prodaných). "
                + "Nejdřív produkty přeřaďte do jiné kategorie.");
        }
        if (archivedCount != null && archivedCount > 0) {
            r.add("Kategorie je přiřazena " + archivedCount + " archivovaným (prodaným) produktům. "
                + "Ty nelze přeřadit v adminu, kategorii proto nelze smazat.");
        }
        if (productCount == null || archivedCount == null) {
            r.add("Počet použití se nepodařilo ověřit.");
        }
        return r;
    }

    /** Sourozenci (stejný rodič, bez kategorie {@code selfId}) nesmí mít stejné slugify(nameCs). */
    private static void checkSiblingDuplicate(PFLCategoryTree tree, Integer parentId, String nameCs, Integer selfId) {
        String key = PFLCategorySlugs.slugify(nameCs);
        tree.byId().values().stream()
            .filter(o -> Objects.equals(o.getParentId(), parentId))
            .filter(o -> !Objects.equals(o.getId(), selfId))
            .filter(o -> key.equals(PFLCategorySlugs.slugify(o.getNameCs())))
            .findFirst()
            .ifPresent(o -> {
                throw new IllegalArgumentException("Na této úrovni už existuje kategorie se stejným názvem („"
                    + o.getNameCs() + "“, #" + o.getId() + ").");
            });
    }

    private void validateManualSlug(String slug, Integer selfId) {
        if (!PFLCategorySlugs.isValidSlug(slug)) {
            throw new IllegalArgumentException(
                "Slug smí obsahovat jen malá písmena bez diakritiky, číslice a jednoduché pomlčky (max. 100 znaků).");
        }
        categoryRepository.findAllBySlug(slug).stream()
            .filter(o -> !Objects.equals(o.getId(), selfId))
            .findFirst()
            .ifPresent(o -> {
                throw new IllegalArgumentException("Slug „" + slug + "“ už používá kategorie #" + o.getId() + ".");
            });
    }

    private static String requireName(String raw) {
        String t = raw == null ? "" : raw.trim();
        if (t.isEmpty()) {
            throw new IllegalArgumentException("Název nesmí být prázdný.");
        }
        if (t.length() > NAME_MAX) {
            throw new IllegalArgumentException("Název může mít nejvýše " + NAME_MAX + " znaků.");
        }
        return t;
    }

    private static String optionalName(String raw) {
        String t = trimToNull(raw);
        if (t != null && t.length() > NAME_MAX) {
            throw new IllegalArgumentException("Název může mít nejvýše " + NAME_MAX + " znaků.");
        }
        return t;
    }

    private static void optionalNameChange(String field, String raw, String current,
                                           Map<String, Object> sets, List<String> unsets) {
        if (raw == null) {
            return;
        }
        String t = optionalName(raw);
        if (t == null) {
            if (current != null) {
                unsets.add(field);
            }
        } else if (!t.equals(current)) {
            sets.put(field, t);
        }
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static void applyPreview(PFLAdminCategoryDTO dto, Map<String, Object> sets, List<String> unsets,
                                     String newSlug, Integer newParent, int newLevel) {
        sets.forEach((k, v) -> {
            switch (k) {
                case "nameCs" -> dto.setNameCs((String) v);
                case "nameEn" -> dto.setNameEn((String) v);
                case "nameDe" -> dto.setNameDe((String) v);
                case "nameFr" -> dto.setNameFr((String) v);
                default -> { }
            }
        });
        unsets.forEach(k -> {
            switch (k) {
                case "nameEn" -> dto.setNameEn(null);
                case "nameDe" -> dto.setNameDe(null);
                case "nameFr" -> dto.setNameFr(null);
                default -> { }
            }
        });
        if (newSlug != null) {
            dto.setSlug(newSlug);
        }
        if (newParent != null) {
            dto.setParentId(newParent);
            dto.setLevel(newLevel);
        }
    }

    private static PFLAdminCategoryDTO toDto(PFLCategoryDAO c, int childCount) {
        return PFLAdminCategoryDTO.builder()
            .id(c.getId())
            .nameCs(c.getNameCs())
            .nameEn(c.getNameEn())
            .nameDe(c.getNameDe())
            .nameFr(c.getNameFr())
            .slug(c.getSlug())
            .level(c.getLevel())
            .parentId(c.getParentId())
            .itemCount(c.getItemCount())
            .childCount(childCount)
            .build();
    }

    private static String currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : "unknown";
    }
}
