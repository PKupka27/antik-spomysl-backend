package cz.antik.newsletter.service.pofil;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.dao.PFLCategoryDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminCategoryRefDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminProductDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminProductPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLAdminProductUpdateRequest;
import cz.antik.newsletter.model.pofil.dto.PFLProductDTO;
import cz.antik.newsletter.model.pofil.mappers.PFLProductMapper;
import cz.antik.newsletter.repository.pofil.PFLCategoryRepository;
import cz.antik.newsletter.repository.pofil.PFLSearchRegex;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/**
 * Admin výpis všech stavů a editace pofil produktů (bez fotek).
 *
 * <p>Zápis výhradně přes {@link MongoTemplate#findAndModify} s {@link Update} ($set/$unset jen změněných
 * polí) – nikdy {@code save()} celého dokumentu, aby se nepřepsala pole, která admin neposlal, ani souběžná
 * rezervace z {@code PFLOrderServiceImpl}. Legacy pole {@code price} (EUR) se nikdy nezapisuje.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PFLAdminProductServiceImpl implements PFLAdminProductService {

    static final Set<String> STATUSES = Set.of("ALL", "FOR_SALE", "SOLD", "HIDDEN", "RESERVED");
    static final Set<String> SORTS = Set.of("", "price_asc", "price_desc", "title_asc", "title_desc", "id_asc", "id_desc");
    /** Bez filtru na adminStatus existuje index jen pro řazení podle pofilId (unique index). */
    static final Set<String> SORTS_FOR_ALL = Set.of("", "id_asc", "id_desc");
    /** Nekoncové stavy objednávky (PFLOrderServiceImpl.VALID_TRANSITIONS); DELIVERED a CANCELLED jsou koncové. */
    static final List<String> ACTIVE_ORDER_STATUSES = List.of("PENDING", "CONFIRMED", "PROCESSING", "SHIPPED");
    static final int MAX_CATEGORY_DEPTH = 20;

    private final MongoTemplate mongoTemplate;
    private final PFLCategoryRepository categoryRepository;
    private final PFLProductMapper productMapper;
    private final PFLExchangeRateService exchangeRateService;

    // ─── Výpis ───────────────────────────────────────────────────────────────

    @Override
    public PFLAdminProductPageDTO search(String status, String queryText, Integer categoryId, String sort, int page, int size) {
        String st = status == null || status.isBlank() ? "ALL" : status.trim().toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(st)) {
            throw new IllegalArgumentException("Neznámý stav: " + status);
        }
        String so = sort == null ? "" : sort.trim();
        if (!SORTS.contains(so)) {
            throw new IllegalArgumentException("Neznámé řazení: " + sort);
        }
        boolean all = "ALL".equals(st);
        if (all && !SORTS_FOR_ALL.contains(so)) {
            throw new IllegalArgumentException("Pro všechny stavy lze řadit jen podle ID.");
        }

        List<Criteria> and = new ArrayList<>();
        if (!all) {
            and.add(where("adminStatus").is(st));
        }
        if (categoryId != null) {
            // equals nad polem = pole obsahuje hodnotu
            and.add(where("categoryIds").is(categoryId));
        }
        if (queryText != null && !queryText.isBlank()) {
            String trimmed = queryText.trim();
            String rx = PFLSearchRegex.build(trimmed);
            if (trimmed.matches("\\d{1,9}")) {
                int num = Integer.parseInt(trimmed);
                and.add(new Criteria().orOperator(
                    where("pofilId").is(num),
                    where("ident").is(num),
                    where("title").regex(rx, "i"),
                    where("description").regex(rx, "i")));
            } else {
                and.add(new Criteria().orOperator(
                    where("title").regex(rx, "i"),
                    where("description").regex(rx, "i")));
            }
        }

        Query q = new Query();
        if (!and.isEmpty()) {
            q.addCriteria(and.size() == 1 ? and.get(0) : new Criteria().andOperator(and.toArray(new Criteria[0])));
        }
        long total = mongoTemplate.count(q, PFLProductDAO.class);

        // Řazení odpovídá existujícím indexům (pfl_sort_[cat_]status_*); žádné nové indexy ani allowDiskUse.
        // price_* záměrně jen podle priceCzk (bez sekundárního klíče) – index je (adminStatus, priceCzk).
        q.with(switch (so) {
            case "price_asc" -> Sort.by(Sort.Direction.ASC, "priceCzk");
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "priceCzk");
            case "title_asc" -> Sort.by(Sort.Direction.ASC, "title");
            case "title_desc" -> Sort.by(Sort.Direction.DESC, "title");
            case "id_asc" -> Sort.by(Sort.Direction.ASC, "pofilId");
            case "id_desc" -> Sort.by(Sort.Direction.DESC, "pofilId");
            default -> all ? Sort.by(Sort.Direction.DESC, "pofilId") : Sort.by(Sort.Direction.DESC, "insertedAt");
        });
        q.skip((long) page * size);
        q.limit(size);
        q.fields().exclude("description");

        List<PFLProductDAO> data = mongoTemplate.find(q, PFLProductDAO.class);

        Set<Integer> mainCategoryIds = data.stream()
            .map(PFLProductDAO::getCategoryId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Integer, String> categoryNames = mainCategoryIds.isEmpty() ? Map.of()
            : categoryRepository.findAllById(mainCategoryIds).stream()
                .filter(c -> c.getNameCs() != null)
                .collect(Collectors.toMap(PFLCategoryDAO::getId, PFLCategoryDAO::getNameCs, (a, b) -> a));

        PFLExchangeRateService.Rates rates = exchangeRateService.current();
        List<PFLAdminProductDTO> items = data.stream()
            .map(dao -> {
                PFLAdminProductDTO dto = toBaseDTO(dao, rates);
                dto.setCategoryName(dao.getCategoryId() != null ? categoryNames.get(dao.getCategoryId()) : null);
                dto.setDescription(null);
                return dto;
            })
            .toList();

        return PFLAdminProductPageDTO.builder()
            .items(items)
            .total(total)
            .page(page)
            .pageSize(size)
            .totalPages((int) ((total + size - 1) / size))
            .build();
    }

    // ─── Detail ──────────────────────────────────────────────────────────────

    @Override
    public PFLAdminProductDTO get(Integer pofilId) {
        return toDetailDTO(load(pofilId));
    }

    // ─── Editace ─────────────────────────────────────────────────────────────

    @Override
    public PFLAdminProductDTO update(Integer pofilId, PFLAdminProductUpdateRequest req) {
        PFLProductDAO dao = load(pofilId);
        if (req == null || isEmpty(req)) {
            throw new IllegalArgumentException("Žádná změna k uložení.");
        }

        Update update = new Update();
        List<String> changed = new ArrayList<>();

        if (req.getTitle() != null) {
            String title = req.getTitle().trim();
            if (title.isEmpty()) {
                throw new IllegalArgumentException("Název nesmí být prázdný.");
            }
            if (!title.equals(dao.getTitle())) {
                update.set("title", title);
                changed.add("title");
            }
        }
        optionalText(update, changed, "description", req.getDescription(), dao.getDescription());
        optionalText(update, changed, "era", req.getEra(), dao.getEra());
        optionalText(update, changed, "condition", req.getCondition(), dao.getCondition());
        optionalText(update, changed, "location", req.getLocation(), dao.getLocation());
        optionalText(update, changed, "publisher", req.getPublisher(), dao.getPublisher());
        optionalText(update, changed, "photographer", req.getPhotographer(), dao.getPhotographer());
        optionalText(update, changed, "technique",
            req.getTechnique() != null ? req.getTechnique().toLowerCase(Locale.ROOT) : null, dao.getTechnique());

        // Jen priceCzk (Long); legacy EUR „price“ se nikdy nezapisuje.
        if (req.getPriceCzk() != null && !req.getPriceCzk().equals(dao.getPriceCzk())) {
            update.set("priceCzk", req.getPriceCzk());
            changed.add("priceCzk");
        }
        if (req.getDiscount() != null && !req.getDiscount().equals(dao.getDiscount())) {
            update.set("discount", req.getDiscount());
            changed.add("discount");
        }
        if (req.getVatIncluded() != null && !req.getVatIncluded().equals(dao.getVatIncluded())) {
            update.set("vatIncluded", req.getVatIncluded());
            changed.add("vatIncluded");
        }

        boolean stockChanged = req.getStock() != null && !req.getStock().equals(dao.getStock());
        boolean statusChanged = req.getAdminStatus() != null && !req.getAdminStatus().equals(dao.getAdminStatus());
        if (stockChanged || statusChanged) {
            Integer newStock = stockChanged ? req.getStock() : dao.getStock();
            String newStatus = statusChanged ? req.getAdminStatus() : dao.getAdminStatus();
            validateStockStatus(newStatus, newStock);

            List<String> active = activeOrderNumbers(pofilId);
            if (!active.isEmpty()) {
                throw PFLProductConflictException.activeOrder(active);
            }
            if (stockChanged) {
                update.set("stock", req.getStock());
                changed.add("stock");
            }
            if (statusChanged) {
                update.set("adminStatus", req.getAdminStatus());
                changed.add("adminStatus");
                if ("SOLD".equals(dao.getAdminStatus())) {
                    // Stejně jako restoreProductStock: produkt zmizí ze záložky Prodané.
                    update.unset("soldAt");
                    update.unset("soldOrderNumber");
                }
                // Ruční SOLD: soldAt se nenastavuje (záložka Prodané takové kusy záměrně nevrací).
            }
        }

        if (req.getCategoryId() != null || req.getExtraCategoryIds() != null) {
            applyCategories(dao, req, update, changed);
        }

        if (changed.isEmpty()) {
            return toDetailDTO(dao);
        }

        Criteria guard = where("pofilId").is(pofilId);
        if (stockChanged || statusChanged) {
            // Optimistická kontrola: souběžná rezervace (PFLOrderServiceImpl) mění stock/adminStatus.
            guard = guard.and("stock").is(dao.getStock()).and("adminStatus").is(dao.getAdminStatus());
        }
        PFLProductDAO saved = mongoTemplate.findAndModify(query(guard), update,
            FindAndModifyOptions.options().returnNew(true), PFLProductDAO.class);
        if (saved == null) {
            throw PFLProductConflictException.changed();
        }

        log.info("pofil admin update pofilId={} fields={} by={}", pofilId, changed, currentUser());
        return toDetailDTO(saved);
    }

    // ─── Pomocné ─────────────────────────────────────────────────────────────

    private PFLProductDAO load(Integer pofilId) {
        PFLProductDAO dao = pofilId == null ? null
            : mongoTemplate.findOne(query(where("pofilId").is(pofilId)), PFLProductDAO.class);
        if (dao == null) {
            throw new PFLNotFoundException("Product not found: " + pofilId);
        }
        return dao;
    }

    private static boolean isEmpty(PFLAdminProductUpdateRequest r) {
        return r.getTitle() == null && r.getDescription() == null && r.getPriceCzk() == null && r.getStock() == null
            && r.getDiscount() == null && r.getAdminStatus() == null && r.getVatIncluded() == null && r.getEra() == null
            && r.getCondition() == null && r.getLocation() == null && r.getPublisher() == null
            && r.getPhotographer() == null && r.getTechnique() == null && r.getCategoryId() == null
            && r.getExtraCategoryIds() == null;
    }

    /** null = beze změny; prázdný řetězec po trim = $unset; jinak $set, liší-li se od uložené hodnoty. */
    private static void optionalText(Update update, List<String> changed, String field, String value, String current) {
        if (value == null) {
            return;
        }
        String v = value.trim();
        if (v.isEmpty()) {
            if (current != null) {
                update.unset(field);
                changed.add(field);
            }
        } else if (!v.equals(current)) {
            update.set(field, v);
            changed.add(field);
        }
    }

    private static void validateStockStatus(String status, Integer stock) {
        if ("FOR_SALE".equals(status) && (stock == null || stock < 1)) {
            throw new IllegalArgumentException("Produkt na prodej (FOR_SALE) musí mít sklad alespoň 1.");
        }
        if ("SOLD".equals(status) && (stock == null || stock != 0)) {
            throw new IllegalArgumentException("Prodaný produkt (SOLD) musí mít sklad 0.");
        }
    }

    List<String> activeOrderNumbers(Integer pofilId) {
        Query q = query(where("items.pofilId").is(pofilId).and("status").in(ACTIVE_ORDER_STATUSES));
        q.fields().include("orderNumber");
        return mongoTemplate.find(q, PFLOrderDAO.class).stream()
            .map(PFLOrderDAO::getOrderNumber)
            .filter(Objects::nonNull)
            .toList();
    }

    /**
     * Kategorie: categoryIds = sjednocení řetězců předků hlavní i všech vedlejších kategorií.
     * itemCount kategorií se NEPŘEPOČÍTÁVÁ (počty doplňuje import/migrace).
     */
    private void applyCategories(PFLProductDAO dao, PFLAdminProductUpdateRequest req, Update update, List<String> changed) {
        Integer newMain = req.getCategoryId() != null ? req.getCategoryId() : dao.getCategoryId();
        if (newMain == null) {
            throw new IllegalArgumentException("Hlavní kategorie musí být vyplněna.");
        }
        Map<Integer, PFLCategoryDAO> known = new HashMap<>();
        List<Integer> extras;
        if (req.getExtraCategoryIds() != null) {
            extras = req.getExtraCategoryIds();
        } else {
            known.putAll(loadCategories(dao.getCategoryIds()));
            extras = deriveExtraIds(dao.getCategoryIds(), dao.getCategoryId(), known);
            // Při změně hlavní kategorie na dosavadní vedlejší ji z vedlejších vyřadíme.
            extras = extras.stream().filter(id -> !id.equals(newMain)).toList();
        }
        if (extras.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Vedlejší kategorie nesmí obsahovat prázdnou hodnotu.");
        }
        if (new HashSet<>(extras).size() != extras.size()) {
            throw new IllegalArgumentException("Vedlejší kategorie obsahují duplicitu.");
        }
        if (extras.contains(newMain)) {
            throw new IllegalArgumentException("Vedlejší kategorie nesmí obsahovat hlavní kategorii.");
        }

        List<Integer> roots = new ArrayList<>();
        roots.add(newMain);
        roots.addAll(extras);
        List<Integer> toLoad = roots.stream().filter(id -> !known.containsKey(id)).toList();
        known.putAll(loadCategories(toLoad));
        for (Integer id : roots) {
            if (!known.containsKey(id)) {
                throw new IllegalArgumentException("Kategorie " + id + " neexistuje.");
            }
        }

        // Dávkově dotáhni předky (po úrovních, max MAX_CATEGORY_DEPTH kol).
        Set<Integer> attempted = new HashSet<>(known.keySet());
        for (int round = 0; round < MAX_CATEGORY_DEPTH; round++) {
            Set<Integer> missing = known.values().stream()
                .map(PFLCategoryDAO::getParentId)
                .filter(p -> p != null && !attempted.contains(p))
                .collect(Collectors.toSet());
            if (missing.isEmpty()) {
                break;
            }
            attempted.addAll(missing);
            known.putAll(loadCategories(missing));
        }

        LinkedHashSet<Integer> categoryIds = new LinkedHashSet<>();
        for (Integer id : roots) {
            Integer cur = id;
            Set<Integer> seen = new HashSet<>();
            for (int depth = 0; cur != null && depth < MAX_CATEGORY_DEPTH && known.containsKey(cur) && seen.add(cur); depth++) {
                categoryIds.add(cur);
                cur = known.get(cur).getParentId();
            }
        }

        List<Integer> newIds = new ArrayList<>(categoryIds);
        boolean mainSame = newMain.equals(dao.getCategoryId());
        boolean idsSame = dao.getCategoryIds() != null && new HashSet<>(dao.getCategoryIds()).equals(categoryIds);
        if (!mainSame || !idsSame) {
            update.set("categoryId", newMain);
            update.set("categoryIds", newIds);
            changed.add("categoryId");
            changed.add("categoryIds");
        }
    }

    private Map<Integer, PFLCategoryDAO> loadCategories(Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        Map<Integer, PFLCategoryDAO> result = new HashMap<>();
        for (PFLCategoryDAO c : categoryRepository.findAllById(new LinkedHashSet<>(ids))) {
            if (c != null && c.getId() != null) {
                result.put(c.getId(), c);
            }
        }
        return result;
    }

    /**
     * Vedlejší kategorie = „listy“ v categoryIds (id, které není parentId žádné jiné kategorie v téže množině)
     * kromě hlavní. Uvažují se jen existující kategorie; pořadí podle categoryIds.
     */
    static List<Integer> deriveExtraIds(List<Integer> categoryIds, Integer mainId, Map<Integer, PFLCategoryDAO> known) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return List.of();
        }
        Set<Integer> present = categoryIds.stream().filter(known::containsKey).collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Integer> parents = present.stream()
            .map(id -> known.get(id).getParentId())
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
        return present.stream()
            .filter(id -> !parents.contains(id) && !id.equals(mainId))
            .toList();
    }

    private PFLAdminProductDTO toDetailDTO(PFLProductDAO dao) {
        PFLAdminProductDTO dto = toBaseDTO(dao, exchangeRateService.current());
        Set<Integer> ids = new LinkedHashSet<>();
        if (dao.getCategoryIds() != null) {
            ids.addAll(dao.getCategoryIds());
        }
        if (dao.getCategoryId() != null) {
            ids.add(dao.getCategoryId());
        }
        Map<Integer, PFLCategoryDAO> known = loadCategories(ids);
        if (dao.getCategoryId() != null && known.containsKey(dao.getCategoryId())) {
            dto.setCategoryName(known.get(dao.getCategoryId()).getNameCs());
        }
        dto.setExtraCategories(deriveExtraIds(dao.getCategoryIds(), dao.getCategoryId(), known).stream()
            .map(id -> PFLAdminCategoryRefDTO.builder().id(id).nameCs(known.get(id).getNameCs()).build())
            .toList());
        dto.setActiveOrderNumbers(activeOrderNumbers(dao.getPofilId()));
        return dto;
    }

    /** Společná pole přes veřejný mapper + ceny (PFLProductServiceImpl.applyPrices) + admin pole z DAO. */
    private PFLAdminProductDTO toBaseDTO(PFLProductDAO dao, PFLExchangeRateService.Rates rates) {
        PFLProductDTO p = productMapper.toDTO(dao);
        PFLProductServiceImpl.applyPrices(p, dao, rates);
        return PFLAdminProductDTO.builder()
            .pofilId(p.getPofilId())
            .ident(p.getIdent())
            .title(p.getTitle())
            .description(p.getDescription())
            .priceCzk(p.getPriceCzk())
            .priceEur(p.getPriceEur())
            .categoryId(p.getCategoryId())
            .categoryIds(p.getCategoryIds())
            .era(p.getEra())
            .condition(p.getCondition())
            .location(dao.getLocation())
            .publisher(p.getPublisher())
            .photographer(p.getPhotographer())
            .technique(p.getTechnique())
            .imageFrontUrl(p.getImageFrontUrl())
            .imageBackUrl(p.getImageBackUrl())
            .isAuction(p.getIsAuction())
            .auctionEndsAt(p.getAuctionEndsAt())
            .stock(p.getStock())
            .discount(p.getDiscount())
            .vatIncluded(p.getVatIncluded())
            .adminStatus(dao.getAdminStatus())
            .soldAt(dao.getSoldAt() != null ? String.valueOf(dao.getSoldAt()) : null)
            .soldOrderNumber(dao.getSoldOrderNumber())
            .reservedOrders(dao.getReservedOrders())
            .insertedAt(p.getInsertedAt())
            .build();
    }

    private static String currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : "unknown";
    }
}
