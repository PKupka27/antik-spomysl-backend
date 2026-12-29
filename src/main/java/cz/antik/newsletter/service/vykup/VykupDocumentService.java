package cz.antik.newsletter.service.vykup;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import cz.antik.newsletter.model.vykup.dao.ItemMode;
import cz.antik.newsletter.model.vykup.dao.PaymentMethod;
import cz.antik.newsletter.model.vykup.dao.PurchaseDocumentDAO;
import cz.antik.newsletter.model.vykup.dao.PurchaseItemDAO;
import cz.antik.newsletter.model.vykup.dao.PurchasePayment;
import cz.antik.newsletter.model.vykup.dao.PurchaseSeller;
import cz.antik.newsletter.model.vykup.dao.PurchaseSignature;
import cz.antik.newsletter.model.vykup.dao.PurchaseStatus;
import cz.antik.newsletter.model.vykup.dao.SignatureType;
import cz.antik.newsletter.model.vykup.dto.CancelRequest;
import cz.antik.newsletter.model.vykup.dto.CreateDocumentRequest;
import cz.antik.newsletter.model.vykup.dto.ItemRequest;
import cz.antik.newsletter.model.vykup.dto.PaymentInput;
import cz.antik.newsletter.model.vykup.dto.PurchaseDocumentDTO;
import cz.antik.newsletter.model.vykup.dto.PurchaseDocumentPageDTO;
import cz.antik.newsletter.model.vykup.dto.PurchaseItemDTO;
import cz.antik.newsletter.model.vykup.dto.UpdateDocumentRequest;
import cz.antik.newsletter.repository.vykup.PurchaseDocumentRepository;
import cz.antik.newsletter.repository.vykup.PurchaseItemRepository;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/**
 * Příjemky výkupu: koncepty, položky, dokončení, storno, výpis.
 *
 * <p>Stavy: DRAFT → COMPLETED → CANCELLED, DRAFT → CANCELLED. Upravovat lze jen DRAFT.
 * Přechody stavů i úpravy hlavičky jsou podmíněné findAndModify (status v podmínce),
 * takže souběžné požadavky nerozbijí stav. Nic se fyzicky nemaže.
 */
@Service
public class VykupDocumentService {

    private final PurchaseDocumentRepository documentRepository;
    private final PurchaseItemRepository itemRepository;
    private final VykupCounterService counterService;
    private final MongoTemplate mongoTemplate;
    private final Clock clock;

    public VykupDocumentService(PurchaseDocumentRepository documentRepository,
                                PurchaseItemRepository itemRepository,
                                VykupCounterService counterService,
                                MongoTemplate mongoTemplate,
                                Clock clock) {
        this.documentRepository = documentRepository;
        this.itemRepository = itemRepository;
        this.counterService = counterService;
        this.mongoTemplate = mongoTemplate;
        this.clock = clock;
    }

    // ─── Dokumenty ───────────────────────────────────────────────────────────

    public PurchaseDocumentDTO create(CreateDocumentRequest req) {
        VykupCounterService.DocumentNumber num = counterService.nextDocumentNumber();
        Instant now = Instant.now(clock);
        PurchaseDocumentDAO doc = PurchaseDocumentDAO.builder()
            .number(num.number())
            .year(num.year())
            .status(PurchaseStatus.DRAFT)
            .seller(req != null ? req.seller() : null)
            .vatMode(req != null ? req.vatMode() : null)
            .payment(PurchasePayment.builder().totalAmount(0L).build())
            .signatures(new ArrayList<>())
            .createdBy(currentUser())
            .createdAt(now)
            .updatedAt(now)
            .build();
        return PurchaseDocumentDTO.from(documentRepository.save(doc), List.of());
    }

    public PurchaseDocumentPageDTO list(Integer year, String status, int page, int size) {
        if (page < 0) {
            throw new VykupValidationException("page musí být ≥ 0");
        }
        if (size < 1 || size > 100) {
            throw new VykupValidationException("size musí být 1–100");
        }
        Criteria c = new Criteria();
        if (year != null) {
            c = c.and("year").is(year);
        }
        if (status != null && !status.isBlank()) {
            c = c.and("status").is(parseStatus(status));
        }
        long total = mongoTemplate.count(new Query(c), PurchaseDocumentDAO.class);
        Query q = new Query(c).with(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<PurchaseDocumentDTO> items = mongoTemplate.find(q, PurchaseDocumentDAO.class).stream()
            .map(d -> PurchaseDocumentDTO.from(d, null))
            .toList();
        return new PurchaseDocumentPageDTO(items, total);
    }

    public PurchaseDocumentDTO get(String id) {
        return withItems(findDocument(id));
    }

    /** PUT hlavičky = úplná náhrada seller, vatMode, payment.method a payment.bankAccount. */
    public PurchaseDocumentDTO updateHeader(String id, UpdateDocumentRequest req) {
        if (req == null) {
            throw new VykupValidationException("Chybí tělo požadavku");
        }
        requireEditable(findDocument(id));
        PaymentInput p = req.payment();
        PurchasePayment payment = PurchasePayment.builder()
            .method(p != null ? p.method() : null)
            .bankAccount(p != null ? trimToNull(p.bankAccount()) : null)
            .totalAmount(sumPrices(activeItems(id)))
            .build();
        PurchaseDocumentDAO updated = updateDraft(id, new Update()
            .set("seller", req.seller())
            .set("vatMode", req.vatMode())
            .set("payment", payment));
        return withItems(updated);
    }

    public PurchaseDocumentDTO complete(String id) {
        PurchaseDocumentDAO doc = findDocument(id);
        if (doc.getStatus() != PurchaseStatus.DRAFT) {
            throw new VykupValidationException(
                "Dokončit lze jen koncept; příjemka " + doc.getNumber() + " je ve stavu " + doc.getStatus());
        }
        List<PurchaseItemDAO> items = activeItems(id);
        List<String> errors = completionErrors(doc, items);
        if (!errors.isEmpty()) {
            throw new VykupValidationException("Příjemku nelze dokončit: " + String.join("; ", errors));
        }
        Instant now = Instant.now(clock);
        PurchaseDocumentDAO updated = mongoTemplate.findAndModify(
            query(where("_id").is(id).and("status").is(PurchaseStatus.DRAFT)),
            new Update()
                .set("status", PurchaseStatus.COMPLETED)
                .set("completedAt", now)
                .set("updatedAt", now)
                .set("payment.totalAmount", sumPrices(items)),
            FindAndModifyOptions.options().returnNew(true),
            PurchaseDocumentDAO.class);
        if (updated == null) {
            throw stateConflict(id, "dokončit");
        }
        return withItems(updated);
    }

    public PurchaseDocumentDTO cancel(String id, CancelRequest req) {
        String reason = req != null ? trimToNull(req.reason()) : null;
        if (reason == null) {
            throw new VykupValidationException("Uveďte důvod storna");
        }
        requireCancellable(findDocument(id));
        Instant now = Instant.now(clock);
        PurchaseDocumentDAO updated = mongoTemplate.findAndModify(
            query(where("_id").is(id).and("status").in(PurchaseStatus.DRAFT, PurchaseStatus.COMPLETED)),
            new Update()
                .set("status", PurchaseStatus.CANCELLED)
                .set("cancelledAt", now)
                .set("cancelledBy", currentUser())
                .set("cancelReason", reason)
                .set("updatedAt", now),
            FindAndModifyOptions.options().returnNew(true),
            PurchaseDocumentDAO.class);
        if (updated == null) {
            throw stateConflict(id, "stornovat");
        }
        return withItems(updated);
    }

    // ─── Položky ─────────────────────────────────────────────────────────────

    public PurchaseItemDTO addItem(String documentId, ItemRequest req) {
        PurchaseDocumentDAO doc = findDocument(documentId);
        requireEditable(doc);
        ItemRequest r = req != null ? req : new ItemRequest(null, null, null, null, null, null, null);
        validateItem(r);
        int itemId = counterService.nextItemId();
        Instant now = Instant.now(clock);
        ItemMode mode = r.mode() != null ? r.mode() : ItemMode.STANDARD;
        PurchaseItemDAO item = PurchaseItemDAO.builder()
            .itemId(itemId)
            .itemCode(VykupNumbers.itemCode(itemId))
            .documentId(doc.getId())
            .documentNumber(doc.getNumber())
            .name(trimToNull(r.name()))
            .description(trimToNull(r.description()))
            .quantity(r.quantity() != null ? r.quantity() : 1)
            .price(r.price())
            .mode(mode)
            .approxQuantity(mode == ItemMode.UNOPENED_BOX ? r.approxQuantity() : null)
            .photos(new ArrayList<>())
            .aiSuggested(Boolean.TRUE.equals(r.aiSuggested()))
            .createdAt(now)
            .updatedAt(now)
            .build();
        PurchaseItemDAO saved = itemRepository.save(item);
        recalcTotal(documentId);
        return PurchaseItemDTO.from(saved);
    }

    /** PUT položky = úplná náhrada name, description, quantity, price, mode, approxQuantity, aiSuggested. */
    public PurchaseItemDTO updateItem(String documentId, String itemRowId, ItemRequest req) {
        if (req == null) {
            throw new VykupValidationException("Chybí tělo požadavku");
        }
        requireEditable(findDocument(documentId));
        requireItem(documentId, itemRowId);
        validateItem(req);
        ItemMode mode = req.mode() != null ? req.mode() : ItemMode.STANDARD;
        PurchaseItemDAO updated = mongoTemplate.findAndModify(
            activeItemQuery(documentId, itemRowId),
            new Update()
                .set("name", trimToNull(req.name()))
                .set("description", trimToNull(req.description()))
                .set("quantity", req.quantity())
                .set("price", req.price())
                .set("mode", mode)
                .set("approxQuantity", mode == ItemMode.UNOPENED_BOX ? req.approxQuantity() : null)
                .set("aiSuggested", Boolean.TRUE.equals(req.aiSuggested()))
                .set("updatedAt", Instant.now(clock)),
            FindAndModifyOptions.options().returnNew(true),
            PurchaseItemDAO.class);
        if (updated == null) {
            throw new VykupNotFoundException("Položka nenalezena");
        }
        recalcTotal(documentId);
        return PurchaseItemDTO.from(updated);
    }

    /** Měkce odebere řádek z konceptu; itemId se znovu nepoužije. */
    public void deleteItem(String documentId, String itemRowId) {
        requireEditable(findDocument(documentId));
        requireItem(documentId, itemRowId);
        Instant now = Instant.now(clock);
        PurchaseItemDAO updated = mongoTemplate.findAndModify(
            activeItemQuery(documentId, itemRowId),
            new Update().set("deletedAt", now).set("deletedBy", currentUser()).set("updatedAt", now),
            FindAndModifyOptions.options().returnNew(true),
            PurchaseItemDAO.class);
        if (updated == null) {
            throw new VykupNotFoundException("Položka nenalezena");
        }
        recalcTotal(documentId);
    }

    // ─── Pomocné metody (i pro VykupUploadService) ───────────────────────────

    public PurchaseDocumentDAO findDocument(String id) {
        return documentRepository.findById(id)
            .orElseThrow(() -> new VykupNotFoundException("Příjemka nenalezena"));
    }

    /** Načte příjemku a ověří, že je to koncept. */
    public PurchaseDocumentDAO requireDraft(String id) {
        PurchaseDocumentDAO doc = findDocument(id);
        requireEditable(doc);
        return doc;
    }

    public PurchaseItemDAO requireItem(String documentId, String itemRowId) {
        return itemRepository.findByIdAndDocumentIdAndDeletedAtIsNull(itemRowId, documentId)
            .orElseThrow(() -> new VykupNotFoundException("Položka nenalezena"));
    }

    /** Podmíněná úprava konceptu (status = DRAFT v podmínce); vrací nový stav. */
    public PurchaseDocumentDAO updateDraft(String id, Update update) {
        PurchaseDocumentDAO updated = mongoTemplate.findAndModify(
            query(where("_id").is(id).and("status").is(PurchaseStatus.DRAFT)),
            update.set("updatedAt", Instant.now(clock)),
            FindAndModifyOptions.options().returnNew(true),
            PurchaseDocumentDAO.class);
        if (updated == null) {
            throw stateConflict(id, "upravit");
        }
        return updated;
    }

    public PurchaseDocumentDTO withItems(PurchaseDocumentDAO doc) {
        return PurchaseDocumentDTO.from(doc, activeItems(doc.getId()).stream().map(PurchaseItemDTO::from).toList());
    }

    static String currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : "unknown";
    }

    // ─── Pravidla stavů a validace ───────────────────────────────────────────

    static void requireEditable(PurchaseDocumentDAO doc) {
        if (doc.getStatus() != PurchaseStatus.DRAFT) {
            throw new VykupValidationException(
                "Příjemku " + doc.getNumber() + " ve stavu " + doc.getStatus() + " nelze upravovat");
        }
    }

    static void requireCancellable(PurchaseDocumentDAO doc) {
        if (doc.getStatus() == PurchaseStatus.CANCELLED) {
            throw new VykupValidationException("Příjemka " + doc.getNumber() + " je už stornovaná");
        }
    }

    /** Všechny důvody, proč příjemku nelze dokončit (prázdný seznam = lze). */
    static List<String> completionErrors(PurchaseDocumentDAO doc, List<PurchaseItemDAO> items) {
        List<String> errors = new ArrayList<>();
        PurchaseSeller s = doc.getSeller();
        if (s == null || isBlank(s.getName())) {
            errors.add("chybí jméno prodávajícího");
        }
        if (s == null || isBlank(s.getAddress())) {
            errors.add("chybí adresa prodávajícího");
        }
        if (s == null || isBlank(s.getIdDocumentNumber())) {
            errors.add("chybí číslo dokladu totožnosti prodávajícího");
        }
        if (doc.getVatMode() == null) {
            errors.add("chybí režim DPH");
        }
        if (items == null || items.isEmpty()) {
            errors.add("příjemka nemá žádnou položku");
        } else {
            for (PurchaseItemDAO i : items) {
                String label = "položka " + i.getItemCode();
                if (isBlank(i.getName())) {
                    errors.add(label + ": chybí název");
                }
                if (i.getQuantity() == null || i.getQuantity() < 1) {
                    errors.add(label + ": počet kusů musí být alespoň 1");
                }
                if (i.getPrice() == null || i.getPrice() < 0) {
                    errors.add(label + ": chybí cena nebo je záporná");
                }
            }
        }
        PurchasePayment p = doc.getPayment();
        PaymentMethod method = p != null ? p.getMethod() : null;
        if (method == null) {
            errors.add("chybí způsob platby");
        }
        boolean sellerSigned = hasSignature(doc, SignatureType.SELLER);
        if (method == PaymentMethod.TRANSFER) {
            if (isBlank(p.getBankAccount())) {
                errors.add("chybí číslo účtu pro převod");
            }
            if (!sellerSigned) {
                errors.add("chybí podpis prodávajícího");
            }
        } else if (method == PaymentMethod.CASH) {
            if (!sellerSigned) {
                errors.add("chybí podpis prodávajícího");
            }
            if (!hasSignature(doc, SignatureType.CASH_RECEIPT)) {
                errors.add("chybí podpis převzetí hotovosti");
            }
        }
        return errors;
    }

    static long sumPrices(List<PurchaseItemDAO> items) {
        return items.stream().map(PurchaseItemDAO::getPrice).filter(Objects::nonNull).mapToLong(Long::longValue).sum();
    }

    private static void validateItem(ItemRequest r) {
        List<String> errors = new ArrayList<>();
        if (r.quantity() != null && r.quantity() < 1) {
            errors.add("počet kusů musí být alespoň 1");
        }
        if (r.price() != null && r.price() < 0) {
            errors.add("cena nesmí být záporná");
        }
        if (r.approxQuantity() != null && r.approxQuantity() < 1) {
            errors.add("přibližný počet kusů musí být alespoň 1");
        }
        if (!errors.isEmpty()) {
            throw new VykupValidationException("Neplatná položka: " + String.join("; ", errors));
        }
    }

    private static boolean hasSignature(PurchaseDocumentDAO doc, SignatureType type) {
        List<PurchaseSignature> sigs = doc.getSignatures();
        return sigs != null && sigs.stream().anyMatch(sig -> sig.getType() == type && !isBlank(sig.getS3Key()));
    }

    private static PurchaseStatus parseStatus(String status) {
        try {
            return PurchaseStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new VykupValidationException("Neplatný stav: " + status + " (povoleno DRAFT, COMPLETED, CANCELLED)");
        }
    }

    private List<PurchaseItemDAO> activeItems(String documentId) {
        return itemRepository.findByDocumentIdAndDeletedAtIsNullOrderByItemIdAsc(documentId);
    }

    private void recalcTotal(String documentId) {
        mongoTemplate.updateFirst(
            query(where("_id").is(documentId).and("status").is(PurchaseStatus.DRAFT)),
            new Update().set("payment.totalAmount", sumPrices(activeItems(documentId)))
                        .set("updatedAt", Instant.now(clock)),
            PurchaseDocumentDAO.class);
    }

    private static Query activeItemQuery(String documentId, String itemRowId) {
        return query(where("_id").is(itemRowId).and("documentId").is(documentId).and("deletedAt").is(null));
    }

    /** Podmíněný update nic nenašel → 404, nebo 400 podle aktuálního stavu. */
    private RuntimeException stateConflict(String id, String action) {
        PurchaseDocumentDAO current = findDocument(id);
        return new VykupValidationException(
            "Příjemku " + current.getNumber() + " ve stavu " + current.getStatus() + " nelze " + action);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
