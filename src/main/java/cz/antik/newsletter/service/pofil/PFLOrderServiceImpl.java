package cz.antik.newsletter.service.pofil;

import org.bson.Document;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import cz.antik.newsletter.configuration.AppPofilProperties;
import cz.antik.newsletter.model.pofil.dao.PFLCounterDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.service.pofil.event.PFLOrderCreatedEvent;
import cz.antik.newsletter.service.pofil.event.PFLOrderStatusChangedEvent;
import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dao.PFLStatusHistoryEntry;
import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLPaymentOptionDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;
import cz.antik.newsletter.model.pofil.mappers.PFLOrderMapper;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import lombok.RequiredArgsConstructor;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

@Service
@RequiredArgsConstructor
public class PFLOrderServiceImpl implements PFLOrderService {

    /**
     * Payment options. Bank transfer only for postal methods (not personal pickup);
     * cash only on personal pickup. {@code shippingOptionIds == null} would mean "all methods".
     */
    private static final List<PFLPaymentOptionDTO> PAYMENT_OPTIONS = List.of(
        PFLPaymentOptionDTO.builder().id(1).name("Bankovním převodem").bankTransfer(true)
            .shippingOptionIds(List.copyOf(new TreeSet<>(PFLShippingMethods.POSTAL))).build(),
        PFLPaymentOptionDTO.builder().id(2).name("Hotově při osobním odběru").bankTransfer(false)
            .shippingOptionIds(List.of(PFLShippingMethods.PERSONAL_PICKUP)).build()
    );

    static final String MSG_PICKUP_CASH_ONLY = "Osobní odběr lze zaplatit pouze hotově při převzetí.";
    static final String MSG_CASH_PICKUP_ONLY = "Platba hotově je možná jen při osobním odběru.";
    static final String MSG_PAYMENT_NOT_AVAILABLE = "Zvolený způsob platby není pro tuto dopravu dostupný.";
    static final String MSG_VALUABLE_DOMESTIC_ONLY = "Cenné psaní posíláme jen v rámci České republiky.";
    static final String MSG_SHIPPING_NOT_AVAILABLE = "Pro zvolenou zemi tento způsob dopravy nenabízíme.";

    /** Human-readable (Czech) reason why the payment/shipping combination is rejected. */
    static String paymentNotAvailableMessage(int paymentId, int shippingId) {
        if (shippingId == PFLShippingMethods.PERSONAL_PICKUP && paymentId == 1) return MSG_PICKUP_CASH_ONLY;
        if (paymentId == 2 && shippingId != PFLShippingMethods.PERSONAL_PICKUP) return MSG_CASH_PICKUP_ONLY;
        return MSG_PAYMENT_NOT_AVAILABLE;
    }

    /**
     * Returns true when the given payment option is allowed for the given shipping method.
     * A payment option with {@code shippingOptionIds == null} is compatible with all shipping methods.
     */
    static boolean isPaymentAllowed(int paymentId, int shippingId) {
        return PAYMENT_OPTIONS.stream()
            .filter(p -> p.getId() == paymentId)
            .findFirst()
            .map(p -> p.getShippingOptionIds() == null || p.getShippingOptionIds().contains(shippingId))
            .orElse(false);
    }

    /**
     * Allowed state transitions:
     * PENDING    → CONFIRMED | CANCELLED
     * CONFIRMED  → PROCESSING | SHIPPED | CANCELLED
     * PROCESSING → SHIPPED | CANCELLED
     * SHIPPED    → DELIVERED
     * DELIVERED  → (terminal)
     * CANCELLED  → (terminal)
     */
    private static final Map<String, Set<String>> VALID_TRANSITIONS = Map.of(
        "PENDING",    Set.of("CONFIRMED", "CANCELLED"),
        "CONFIRMED",  Set.of("PROCESSING", "SHIPPED", "CANCELLED"),
        "PROCESSING", Set.of("SHIPPED", "CANCELLED"),
        "SHIPPED",    Set.of("DELIVERED"),
        "DELIVERED",  Set.of(),
        "CANCELLED",  Set.of()
    );


    private final PFLOrderRepository orderRepository;
    private final MongoTemplate mongoTemplate;
    private final PFLOrderMapper orderMapper;
    private final AppPofilProperties appPofilProperties;
    private final PFLExchangeRateService exchangeRateService;
    private final ApplicationEventPublisher eventPublisher;
    private final cz.antik.newsletter.repository.pofil.PFLShippingConfigRepository shippingConfigRepository;
    private final Clock clock;

    private static final java.util.regex.Pattern COUNTRY_CODE_PATTERN =
        java.util.regex.Pattern.compile("^[A-Z]{2}$");

    @Override
    public PFLOrderDTO createOrder(PFLCreateOrderRequest request) {
        // Kurzy se čtou JEDNOU a platí pro celou objednávku. Kurz pro zákazníky (EUR položek, dopravy, součtů,
        // DPH) se uloží jako exchangeRateEurCzk; interní jen pro převody EUR → Kč (produkt bez priceCzk, doprava bez ratesCzk).
        final PFLExchangeRateService.Rates rates = exchangeRateService.current();
        final double customerRate = rates.eurCzkCustomer();
        final double internalRate = rates.eurCzk();

        // 1. Validate country format
        if (request.getBillingCountry() == null ||
                !COUNTRY_CODE_PATTERN.matcher(request.getBillingCountry().trim()).matches()) {
            throw new IllegalArgumentException("billingCountry must be an ISO 3166-1 alpha-2 code (e.g. CZ)");
        }
        if (Boolean.TRUE.equals(request.getDifferentDeliveryAddress())) {
            if (request.getDeliveryCountry() == null ||
                    !COUNTRY_CODE_PATTERN.matcher(request.getDeliveryCountry().trim()).matches()) {
                throw new IllegalArgumentException("deliveryCountry must be an ISO 3166-1 alpha-2 code (e.g. CZ)");
            }
        }

        // 2. Resolve shipping country (delivery takes precedence when explicitly set)
        String shippingCountry = Boolean.TRUE.equals(request.getDifferentDeliveryAddress())
            ? request.getDeliveryCountry().trim().toUpperCase()
            : request.getBillingCountry().trim().toUpperCase();

        // 3. Validate shipping / payment option
        Integer shippingId = request.getShippingOptionId();
        if (!PFLShippingMethods.isKnown(shippingId)) {
            throw new IllegalArgumentException("Invalid shippingOptionId: " + shippingId);
        }

        // Resolve and validate payment before any DB/repo access (avoids wasted I/O on incompatible combos)
        PFLPaymentOptionDTO payment = PAYMENT_OPTIONS.stream()
            .filter(p -> p.getId() != null && p.getId().equals(request.getPaymentOptionId()))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Invalid paymentOptionId: " + request.getPaymentOptionId()));

        if (!isPaymentAllowed(payment.getId(), shippingId)) {
            throw new PFLPaymentNotAvailableException(paymentNotAvailableMessage(payment.getId(), shippingId));
        }

        // Domestic-only methods (cenné psaní) are rejected abroad even when config still holds a rate
        if (!PFLShippingMethods.isAllowedForCountry(shippingId, shippingCountry)) {
            throw new PFLShippingNotAvailableException(MSG_VALUABLE_DOMESTIC_ONLY);
        }

        PFLShippingOptionDTO shipping;
        long shippingCostCzk;
        if (shippingId == PFLShippingMethods.PERSONAL_PICKUP) {
            // Personal pickup: always available, always free
            shippingCostCzk = 0L;
            shipping = PFLShippingOptionDTO.builder()
                .id(shippingId).name(PFLShippingMethods.NAMES.get(shippingId)).cost(0.0).costCzk(0L).build();
        } else {
            // Load config and validate country + method availability
            var config = shippingConfigRepository.findById("default");
            var countryEntry = config.map(c -> c.getCountries())
                .filter(java.util.Objects::nonNull)
                .flatMap(list -> list.stream()
                    .filter(e -> shippingCountry.equals(e.getCode()) && Boolean.TRUE.equals(e.getEnabled()))
                    .findFirst());
            if (countryEntry.isEmpty()) {
                throw new PFLShippingNotAvailableException(MSG_SHIPPING_NOT_AVAILABLE);
            }
            // ratesCzk (hlavní) ?: round(rates_EUR × interní kurz); bez klíče v obou mapách se způsob nenabízí
            Long costCzk = PFLShippingMethods.costCzk(countryEntry.get(), String.valueOf(shippingId), internalRate);
            if (costCzk == null) {
                throw new PFLShippingNotAvailableException(MSG_SHIPPING_NOT_AVAILABLE);
            }
            shippingCostCzk = costCzk;
            shipping = PFLShippingOptionDTO.builder()
                .id(shippingId).name(PFLShippingMethods.NAMES.get(shippingId))
                .cost(PFLPricing.eurFromCzkDouble(shippingCostCzk, customerRate)).costCzk(shippingCostCzk).build();
        }

        // 4. null quantity → default 1
        request.getItems().forEach(item -> {
            if (item.getQuantity() == null) item.setQuantity(1);
        });

        // 5. Duplicate pofilId check
        Set<Integer> seen = new HashSet<>();
        List<Integer> duplicates = request.getItems().stream()
            .map(PFLOrderItemDTO::getPofilId)
            .filter(id -> !seen.add(id))
            .collect(Collectors.toList());
        if (!duplicates.isEmpty()) {
            throw new IllegalArgumentException("Duplicate pofilIds in order: " + duplicates);
        }

        // 6. Delivery address cross-field validation
        if (Boolean.TRUE.equals(request.getDifferentDeliveryAddress())) {
            Map<String, String> deliveryFields = new LinkedHashMap<>();
            deliveryFields.put("deliveryName",    request.getDeliveryName());
            deliveryFields.put("deliveryStreet",  request.getDeliveryStreet());
            deliveryFields.put("deliveryCity",    request.getDeliveryCity());
            deliveryFields.put("deliveryZip",     request.getDeliveryZip());
            deliveryFields.put("deliveryCountry", request.getDeliveryCountry());
            List<String> missing = deliveryFields.entrySet().stream()
                .filter(e -> e.getValue() == null || e.getValue().isBlank())
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
            if (!missing.isEmpty()) {
                throw new IllegalArgumentException("Missing delivery address fields: " + missing);
            }
        }

        // 7. Generate sequential order number.
        // year < orderNumberNewFormatFromYear → YYYYNNNNN do 2026 (e.g. "202600001")
        // year ≥ orderNumberNewFormatFromYear → 1027NNNNN od 2027 (e.g. "102700001")
        // NOTE: The sequence is generated before reservation, so cancelled reservations
        // will create gaps in variableSymbol. This is acceptable (documented intentionally).
        int year = ZonedDateTime.now(clock).getYear();
        long seq = nextOrderSeq(year);
        String orderNumber = PFLOrderNumbers.format(
            year, seq,
            appPofilProperties.orderNumberNewFormatFromYear());
        String variableSymbol = orderNumber; // all digits, ≤10 chars
        String accessToken = generateAccessToken();
        long now = Instant.now(clock).getEpochSecond();

        // 8. Atomic reservation — single aggregation-pipeline findAndModify per item.
        //    Stage 1: decrement stock AND set reservedOrderNumber atomically.
        //    Stage 2: conditionally promote adminStatus to SOLD (when new stock == 0).
        //    Compensating rollback on any failure restores only products with our orderNumber.
        List<PFLOrderItemDAO> items = new ArrayList<>();
        List<PFLOrderItemDTO> reservedSoFar = new ArrayList<>();

        try {
            for (PFLOrderItemDTO itemDTO : request.getItems()) {
                int qty = itemDTO.getQuantity();

                Query q = query(where("pofilId").is(itemDTO.getPofilId())
                    .and("adminStatus").is("FOR_SALE")
                    .and("stock").gte(qty));

                // Aggregation pipeline update — two $set stages so stage 2 sees the new stock value
                AggregationOperation stage1 = ctx -> new Document("$set", new Document()
                    .append("stock", new Document("$subtract", List.of("$stock", qty)))
                    .append("reservedOrders", new Document("$concatArrays", List.of(
                        new Document("$ifNull", List.of("$reservedOrders", List.of())),
                        List.of(orderNumber))))
                    .append("reservedOrderNumber", orderNumber));

                AggregationOperation stage2 = ctx -> new Document("$set", new Document()
                    .append("adminStatus", new Document("$cond", List.of(
                        new Document("$lte", List.of("$stock", 0L)), "SOLD", "$adminStatus")))
                    .append("soldAt", new Document("$cond", List.of(
                        new Document("$lte", List.of("$stock", 0L)), now, "$$REMOVE")))
                    .append("soldOrderNumber", new Document("$cond", List.of(
                        new Document("$lte", List.of("$stock", 0L)), orderNumber, "$$REMOVE"))));

                PFLProductDAO updated = mongoTemplate.findAndModify(
                    q,
                    AggregationUpdate.from(List.of(stage1, stage2)),
                    FindAndModifyOptions.options().returnNew(true),
                    PFLProductDAO.class);

                if (updated == null) {
                    PFLProductDAO current = mongoTemplate.findOne(
                        query(where("pofilId").is(itemDTO.getPofilId())), PFLProductDAO.class);
                    int available = (current != null && current.getStock() != null) ? current.getStock() : 0;
                    throw new PFLOrderValidationException(
                        List.of(itemDTO.getPofilId()), Map.of(itemDTO.getPofilId(), available));
                }

                reservedSoFar.add(itemDTO);

                // Cena vždy ze serveru (snapshot produktu), hodnota od klienta se ignoruje.
                long priceCzk = PFLPricing.discountedCzk(
                    PFLPricing.effectiveCzk(updated.getPriceCzk(), updated.getPrice(), internalRate, updated.getPofilId()),
                    updated.getDiscount(), appPofilProperties.discountsEnabled());

                items.add(PFLOrderItemDAO.builder()
                    .pofilId(updated.getPofilId())
                    .ident(updated.getIdent())
                    .title(updated.getTitle())
                    .priceCzk(priceCzk)
                    .price(PFLPricing.eurFromCzkDouble(priceCzk, customerRate))
                    .imageFrontUrl(updated.getImageFrontUrl())
                    .quantity(qty)
                    .vatIncluded(Boolean.TRUE.equals(updated.getVatIncluded()))
                    .build());
            }

            // 9. Compute totals and financial metadata — vše v Kč; EUR jen odvozené pro zobrazení.
            long subtotalCzk = items.stream()
                .mapToLong(i -> i.getPriceCzk() * i.getQuantity())
                .sum();
            long totalCzk = subtotalCzk + shippingCostCzk; // částka k úhradě

            BigDecimal subtotal = items.stream()
                .map(i -> PFLPricing.eurFromCzk(i.getPriceCzk(), customerRate).multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal shippingEur = PFLPricing.eurFromCzk(shippingCostCzk, customerRate);
            BigDecimal total = subtotal.add(shippingEur);

            double vatRateVal = 0.0;
            double vatAmountVal = 0.0;
            Long vatAmountCzk = null;
            boolean priceIncludesVat = false;
            if (appPofilProperties.vatPayer()) {
                vatRateVal = appPofilProperties.vatRate();
                vatAmountCzk = BigDecimal.valueOf(totalCzk)
                    .multiply(BigDecimal.valueOf(vatRateVal))
                    .divide(BigDecimal.ONE.add(BigDecimal.valueOf(vatRateVal)), 0, RoundingMode.HALF_UP)
                    .longValueExact();
                vatAmountVal = PFLPricing.eurFromCzkDouble(vatAmountCzk, customerRate);
                priceIncludesVat = true;
            }

            // VAT-items breakdown: always computed, independent of global vatPayer flag.
            // Poštovné není zahrnuto — DPH u dopravy smíšené objednávky potvrdí účetní Iva.
            // TODO: add shipping VAT when accountant confirms the applicable rate.
            PFLVatCalculator.Result vatItems = PFLVatCalculator.computeCzk(
                items, appPofilProperties.vatRate(), customerRate);

            // 10. Build order with initial status history entry
            PFLOrderDAO dao = PFLOrderDAO.builder()
                .orderNumber(orderNumber)
                .variableSymbol(variableSymbol)
                .status("PENDING")
                .statusHistory(new ArrayList<>(List.of(
                    PFLStatusHistoryEntry.builder().status("PENDING").at(now).build()
                )))
                .customerName(request.getCustomerName())
                .customerEmail(request.getCustomerEmail())
                .customerPhone(request.getCustomerPhone())
                .customerCompany(request.getCustomerCompany())
                .billingStreet(request.getBillingStreet())
                .billingCity(request.getBillingCity())
                .billingZip(request.getBillingZip())
                .billingCountry(request.getBillingCountry())
                .deliveryName(Boolean.TRUE.equals(request.getDifferentDeliveryAddress()) ? request.getDeliveryName() : null)
                .deliveryStreet(Boolean.TRUE.equals(request.getDifferentDeliveryAddress()) ? request.getDeliveryStreet() : null)
                .deliveryCity(Boolean.TRUE.equals(request.getDifferentDeliveryAddress()) ? request.getDeliveryCity() : null)
                .deliveryZip(Boolean.TRUE.equals(request.getDifferentDeliveryAddress()) ? request.getDeliveryZip() : null)
                .deliveryCountry(Boolean.TRUE.equals(request.getDifferentDeliveryAddress()) ? request.getDeliveryCountry() : null)
                .items(items)
                .shippingOptionId(shipping.getId())
                .shippingName(shipping.getName())
                .shippingCost(shippingEur.doubleValue())
                .shippingCostCzk(shippingCostCzk)
                .shippingCountry(shippingCountry)
                .paymentOptionId(payment.getId())
                .paymentName(payment.getName())
                .subtotal(subtotal.doubleValue())
                .subtotalCzk(subtotalCzk)
                .total(total.doubleValue())
                .totalCzk(totalCzk)
                .currency("CZK")
                .exchangeRateEurCzk(customerRate)
                .vatRate(vatRateVal)
                .vatAmount(vatAmountVal)
                .vatAmountCzk(vatAmountCzk)
                .priceIncludesVat(priceIncludesVat)
                .vatItemsRate(vatItems.rate())
                .vatItemsGross(vatItems.grossEur())
                .vatItemsVat(vatItems.vatEur())
                .vatItemsBase(vatItems.baseEur())
                .vatItemsGrossCzk(vatItems.grossCzk())
                .vatItemsVatCzk(vatItems.vatCzk())
                .vatItemsBaseCzk(vatItems.baseCzk())
                .note(request.getNote())
                .termsAcceptedAt(now)
                .createdAt(now)
                .updatedAt(now)
                .accessToken(accessToken)
                .build();

            PFLOrderDAO saved = orderRepository.save(dao);
            eventPublisher.publishEvent(new PFLOrderCreatedEvent(this, saved));
            return orderMapper.toDTO(saved);

        } catch (RuntimeException e) {
            rollbackReservations(reservedSoFar, orderNumber);
            throw e;
        }
    }

    @Override
    public PFLOrderDTO updateStatus(String orderNumber, String status, String note,
                                    String trackingNumber, boolean sendEmail, String emailText) {
        // Validate target status before any DB calls (Set.of().contains(null) throws NPE)
        if (status == null || !VALID_TRANSITIONS.containsKey(status)) {
            throw new IllegalArgumentException("Unknown or missing status: " + status);
        }

        PFLOrderDAO order = orderRepository.findByOrderNumber(orderNumber)
            .orElseThrow(() -> new PFLNotFoundException("Order not found: " + orderNumber));

        String current = order.getStatus();
        if (!VALID_TRANSITIONS.get(current).contains(status)) {
            throw new IllegalStateException("Invalid status transition: " + current + " -> " + status);
        }

        long now = Instant.now(clock).getEpochSecond();
        PFLStatusHistoryEntry entry = PFLStatusHistoryEntry.builder()
            .status(status).at(now).by(currentUsername()).note(note).build();

        // Atomic conditional update: succeeds only if status hasn't changed concurrently
        Update update = new Update()
            .set("status", status)
            .set("updatedAt", now)
            .push("statusHistory", entry);
        if (trackingNumber != null && !trackingNumber.isBlank()) {
            update.set("trackingNumber", trackingNumber);
        }

        PFLOrderDAO updated = mongoTemplate.findAndModify(
            query(where("orderNumber").is(orderNumber).and("status").is(current)),
            update,
            FindAndModifyOptions.options().returnNew(true),
            PFLOrderDAO.class);

        if (updated == null) {
            throw new IllegalStateException("Concurrent status change detected for order: " + orderNumber);
        }

        // Restore stock AFTER the status switch to CANCELLED is confirmed
        if ("CANCELLED".equals(status)) {
            restoreStockForOrder(order, orderNumber);
        }

        eventPublisher.publishEvent(new PFLOrderStatusChangedEvent(this, updated, status, sendEmail, emailText));
        return orderMapper.toDTO(updated);
    }

    @Override
    public PFLOrderDTO completeOrder(String orderNumber) {
        // Completing an order = transitioning to DELIVERED via the state machine
        return updateStatus(orderNumber, "DELIVERED", null, null, true);
    }

    // ─── helpers ───────────────────────────────────────────────────────────────

    /** Generates a 32-character URL-safe Base64 token (24 random bytes, no padding). */
    private static String generateAccessToken() {
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Returns the next sequential order number for the given year.
     * Counter key: "order-{year}" in pflCounters collection.
     *
     * Single atomic upsert + $inc:
     * - On first call for a year: creates the counter document and returns the first seq value.
     * - For the configured orderSeqStartYear, the counter is initialised to orderSeqStart via
     *   $setOnInsert so the first seq = orderSeqStart + 1 (e.g. orderSeqStart=0 → seq starts at 1).
     * - All other years start at 1 regardless of orderSeqStart.
     *
     * NOTE: seq numbers can have gaps (aborted reservations consume a seq without creating an order).
     * This is acceptable — variableSymbol gaps are not a legal issue for this use case.
     */
    private long nextOrderSeq(int year) {
        String counterId = "order-" + year;
        long initValue = (appPofilProperties.orderSeqStartYear() != 0
                          && year == appPofilProperties.orderSeqStartYear())
            ? (long) appPofilProperties.orderSeqStart()
            : 0L;

        PFLCounterDAO counter = mongoTemplate.findAndModify(
            query(where("_id").is(counterId)),
            // $setOnInsert + $inc on the same path is rejected by MongoDB (code 40, ConflictingUpdateOperators),
            // so use a pipeline update: seq = (seq ?? initValue) + 1 — works for both insert and update.
            AggregationUpdate.from(List.<AggregationOperation>of(ctx -> new Document("$set",
                new Document("seq", new Document("$add", List.of(
                    new Document("$ifNull", List.of("$seq", initValue)), 1L)))))),
            FindAndModifyOptions.options().returnNew(true).upsert(true),
            PFLCounterDAO.class);

        if (counter == null) {
            throw new RuntimeException("Failed to generate order sequence for year " + year);
        }
        return counter.getSeq();
    }

    /**
     * Compensating rollback: restores stock for every item reserved under this orderNumber.
     * Guard covers new reservedOrders list, legacy reservedOrderNumber scalar, and soldOrderNumber.
     * Two-step update: (1) standard Update for stock/status/pull; (2) aggregation Update for
     * conditional reservedOrderNumber unset (only when it matches this orderNumber).
     */
    private void rollbackReservations(List<PFLOrderItemDTO> reservedItems, String orderNumber) {
        for (PFLOrderItemDTO item : reservedItems) {
            if (item.getPofilId() == null || item.getQuantity() == null) continue;
            restoreProductStock(item.getPofilId(), item.getQuantity(), orderNumber);
        }
    }

    /**
     * Restores stock when an order is CANCELLED.
     * Guard covers new reservedOrders list, legacy reservedOrderNumber scalar, and soldOrderNumber.
     */
    private void restoreStockForOrder(PFLOrderDAO order, String orderNumber) {
        if (order.getItems() == null) return;
        for (PFLOrderItemDAO item : order.getItems()) {
            if (item.getPofilId() == null || item.getQuantity() == null) continue;
            restoreProductStock(item.getPofilId(), item.getQuantity(), orderNumber);
        }
    }

    /**
     * Two-step stock restore for a single product:
     * Step 1 — standard update: inc stock, set FOR_SALE, unset sold fields, pull from reservedOrders.
     * Step 2 — aggregation pipeline: conditionally unset reservedOrderNumber only if it equals orderNumber.
     */
    private void restoreProductStock(int pofilId, int qty, String orderNumber) {
        Query guard = query(where("pofilId").is(pofilId)
            .orOperator(
                where("reservedOrders").is(orderNumber),
                where("reservedOrderNumber").is(orderNumber),
                where("soldOrderNumber").is(orderNumber)));

        mongoTemplate.updateFirst(guard,
            new Update()
                .inc("stock", qty)
                .set("adminStatus", "FOR_SALE")
                .unset("soldAt")
                .unset("soldOrderNumber")
                .pull("reservedOrders", orderNumber),
            PFLProductDAO.class);

        // Conditionally unset reservedOrderNumber only when it equals this orderNumber
        AggregationOperation unsetReserved = ctx -> new Document("$set", new Document()
            .append("reservedOrderNumber", new Document("$cond", List.of(
                new Document("$eq", List.of("$reservedOrderNumber", orderNumber)),
                "$$REMOVE",
                "$reservedOrderNumber"))));
        mongoTemplate.updateFirst(
            query(where("pofilId").is(pofilId)),
            AggregationUpdate.from(List.<AggregationOperation>of(unsetReserved)),
            PFLProductDAO.class);
    }

    // ─── other endpoints ──────────────────────────────────────────────────────

    @Override
    public PFLOrderPageDTO getOrders(int page, int size, String status, String q) {
        List<Criteria> andList = new ArrayList<>();

        if (status != null && !status.isBlank()) {
            andList.add(where("status").is(status));
        }

        if (q != null && !q.isBlank()) {
            String trimmed = q.trim();
            if (trimmed.matches("\\d{1,10}")) {
                // Digit-only: match orderNumber starting with q (anchored prefix search)
                andList.add(where("orderNumber").regex("^" + Pattern.quote(trimmed)));
            } else {
                // Text: case-insensitive match in customerName or customerEmail
                String escaped = Pattern.quote(trimmed);
                andList.add(new Criteria().orOperator(
                    where("customerName").regex(escaped, "i"),
                    where("customerEmail").regex(escaped, "i")
                ));
            }
        }

        Criteria finalCriteria = andList.isEmpty()
            ? new Criteria()
            : new Criteria().andOperator(andList.toArray(new Criteria[0]));

        Sort sort = Sort.by(Sort.Direction.DESC, "createdAt");
        long total = mongoTemplate.count(query(finalCriteria), PFLOrderDAO.class);

        Query pagedQuery = query(finalCriteria).with(sort).skip((long) page * size).limit(size);
        List<PFLOrderDAO> orders = mongoTemplate.find(pagedQuery, PFLOrderDAO.class);

        List<PFLOrderDTO> orderItems = orders.stream()
            .map(orderMapper::toDTO)
            .collect(Collectors.toList());

        return PFLOrderPageDTO.builder()
            .items(orderItems)
            .total(total)
            .build();
    }

    @Override
    public Optional<PFLOrderDTO> getOrderByNumber(String orderNumber) {
        return orderRepository.findByOrderNumber(orderNumber)
            .map(orderMapper::toDTO);
    }

    @Override
    public List<PFLShippingOptionDTO> getShippingOptions(String country) {
        String code = (country != null && !country.isBlank())
            ? country.trim().toUpperCase() : PFLShippingMethods.DOMESTIC_COUNTRY;

        var config = shippingConfigRepository.findById("default");
        var countryEntry = config.map(c -> c.getCountries())
            .filter(java.util.Objects::nonNull)
            .flatMap(list -> list.stream()
                .filter(e -> code.equals(e.getCode()) && Boolean.TRUE.equals(e.getEnabled()))
                .findFirst());

        // Personal pickup is always included; postal methods only with a rate and allowed for the country
        PFLExchangeRateService.Rates rates = exchangeRateService.current();
        return PFLShippingMethods.buildMethods(countryEntry.orElse(null), rates.eurCzkCustomer(), rates.eurCzk());
    }

    @Override
    public List<PFLPaymentOptionDTO> getPaymentOptions(Integer shippingOptionId) {
        if (shippingOptionId == null) {
            return PAYMENT_OPTIONS;
        }
        return PAYMENT_OPTIONS.stream()
            .filter(p -> isPaymentAllowed(p.getId(), shippingOptionId))
            .collect(Collectors.toList());
    }

    /** Username of the logged-in admin (JWT principal) for status history; null when anonymous. */
    private static String currentUsername() {
        org.springframework.security.core.Authentication auth =
            org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) return null;
        return auth.getName();
    }
}
