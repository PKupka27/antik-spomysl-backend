package cz.antik.newsletter.service.pofil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import cz.antik.newsletter.configuration.AppPofilProperties;
import cz.antik.newsletter.model.antik.ConfigurationDTO;
import cz.antik.newsletter.model.pofil.dao.PFLCounterDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dao.PFLStatusHistoryEntry;
import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLPaymentOptionDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;
import cz.antik.newsletter.service.antik.ConfigurationService;
import cz.antik.newsletter.model.pofil.mappers.PFLOrderMapper;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import cz.antik.newsletter.repository.pofil.PFLProductRepository;
import lombok.RequiredArgsConstructor;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

@Service
@RequiredArgsConstructor
public class PFLOrderServiceImpl implements PFLOrderService {

    private static final List<PFLShippingOptionDTO> SHIPPING_OPTIONS = List.of(
        PFLShippingOptionDTO.builder().id(1).name("Osobní odběr").cost(0.0).build(),
        PFLShippingOptionDTO.builder().id(2).name("Obyčejné psaní bez pojištění").cost(2.2).build(),
        PFLShippingOptionDTO.builder().id(3).name("Cenné psaní (doporučeně)").cost(4.4).build()
    );

    private static final List<PFLPaymentOptionDTO> PAYMENT_OPTIONS = List.of(
        PFLPaymentOptionDTO.builder().id(1).name("Bankovním převodem").build()
    );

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

    private static final String EUR_CZK_KEY = "EUR_CZK";
    private static final double EUR_CZK_DEFAULT = 27.0;

    private final PFLOrderRepository orderRepository;
    private final PFLProductRepository productRepository;
    private final MongoTemplate mongoTemplate;
    private final PFLOrderMapper orderMapper;
    private final AppPofilProperties appPofilProperties;
    private final ConfigurationService configurationService;

    @Override
    public PFLOrderDTO createOrder(PFLCreateOrderRequest request) {
        // 1. Validate shipping / payment option
        PFLShippingOptionDTO shipping = SHIPPING_OPTIONS.stream()
            .filter(s -> s.getId() != null && s.getId().equals(request.getShippingOptionId()))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Invalid shippingOptionId: " + request.getShippingOptionId()));

        PFLPaymentOptionDTO payment = PAYMENT_OPTIONS.stream()
            .filter(p -> p.getId() != null && p.getId().equals(request.getPaymentOptionId()))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Invalid paymentOptionId: " + request.getPaymentOptionId()));

        // 2. null quantity → default 1
        request.getItems().forEach(item -> {
            if (item.getQuantity() == null) item.setQuantity(1);
        });

        // 3. Duplicate pofilId check
        Set<Integer> seen = new HashSet<>();
        List<Integer> duplicates = request.getItems().stream()
            .map(PFLOrderItemDTO::getPofilId)
            .filter(id -> !seen.add(id))
            .collect(Collectors.toList());
        if (!duplicates.isEmpty()) {
            throw new IllegalArgumentException("Duplicate pofilIds in order: " + duplicates);
        }

        // 4. Delivery address cross-field validation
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

        // 5. Generate sequential order number — YYYYNNNNN format, e.g. "202600001"
        long now = Instant.now().getEpochSecond();
        int year = ZonedDateTime.now(ZoneId.of("Europe/Prague")).getYear();
        long seq = nextOrderSeq(year);
        String orderNumber = String.format("%d%05d", year, seq);
        String variableSymbol = orderNumber; // all digits, ≤10 chars

        // 6. Atomic reservation (findAndModify per item) with compensating rollback on failure
        List<PFLOrderItemDAO> items = new ArrayList<>();
        List<PFLOrderItemDTO> reservedSoFar = new ArrayList<>();

        try {
            for (PFLOrderItemDTO itemDTO : request.getItems()) {
                int qty = itemDTO.getQuantity();

                // Atomic: decrement stock only if FOR_SALE and stock >= qty
                Query q = query(where("pofilId").is(itemDTO.getPofilId())
                    .and("adminStatus").is("FOR_SALE")
                    .and("stock").gte(qty));
                Update u = new Update().inc("stock", -qty);
                FindAndModifyOptions opts = FindAndModifyOptions.options().returnNew(true);

                PFLProductDAO updated = mongoTemplate.findAndModify(q, u, opts, PFLProductDAO.class);

                if (updated == null) {
                    // Product unavailable — throw; catch block handles rollback
                    throw new PFLOrderValidationException(List.of(itemDTO.getPofilId()));
                }

                reservedSoFar.add(itemDTO);

                // If stock hits 0, mark product as SOLD
                if (updated.getStock() != null && updated.getStock() == 0) {
                    mongoTemplate.updateFirst(
                        query(where("pofilId").is(updated.getPofilId())),
                        new Update()
                            .set("adminStatus", "SOLD")
                            .set("soldAt", now)
                            .set("soldOrderNumber", orderNumber),
                        PFLProductDAO.class
                    );
                }

                items.add(PFLOrderItemDAO.builder()
                    .pofilId(updated.getPofilId())
                    .ident(updated.getIdent())
                    .title(updated.getTitle())
                    .price(calculateItemPrice(updated))
                    .imageFrontUrl(updated.getImageFrontUrl())
                    .quantity(qty)
                    .build());
            }

            // 7. Compute totals and financial metadata
            BigDecimal subtotal = items.stream()
                .map(i -> BigDecimal.valueOf(i.getPrice()).multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
            BigDecimal total = subtotal.add(BigDecimal.valueOf(shipping.getCost()))
                .setScale(2, RoundingMode.HALF_UP);

            double exchangeRate = parseExchangeRate(configurationService.findByKey(EUR_CZK_KEY), EUR_CZK_DEFAULT);
            long totalCzk = Math.round(total.doubleValue() * exchangeRate);

            double vatRateVal = 0.0;
            double vatAmountVal = 0.0;
            boolean priceIncludesVat = false;
            if (appPofilProperties.vatPayer()) {
                vatRateVal = appPofilProperties.vatRate();
                BigDecimal vatAmount = total
                    .multiply(BigDecimal.valueOf(vatRateVal))
                    .divide(BigDecimal.ONE.add(BigDecimal.valueOf(vatRateVal)), 2, RoundingMode.HALF_UP);
                vatAmountVal = vatAmount.doubleValue();
                priceIncludesVat = true;
            }

            // 8. Build order with initial status history entry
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
                .shippingCost(shipping.getCost())
                .paymentOptionId(payment.getId())
                .paymentName(payment.getName())
                .subtotal(subtotal.doubleValue())
                .total(total.doubleValue())
                .currency("EUR")
                .exchangeRateEurCzk(exchangeRate)
                .totalCzk(totalCzk)
                .vatRate(vatRateVal)
                .vatAmount(vatAmountVal)
                .priceIncludesVat(priceIncludesVat)
                .note(request.getNote())
                .termsAcceptedAt(now)
                .createdAt(now)
                .updatedAt(now)
                .build();

            PFLOrderDAO saved = orderRepository.save(dao);
            return orderMapper.toDTO(saved);

        } catch (RuntimeException e) {
            // Compensating rollback: restore stock for every item reserved so far
            rollbackReservations(reservedSoFar);
            throw e;
        }
    }

    @Override
    public PFLOrderDTO updateStatus(String orderNumber, String status, String note) {
        PFLOrderDAO order = orderRepository.findByOrderNumber(orderNumber)
            .orElseThrow(() -> new RuntimeException("Order not found: " + orderNumber));

        String current = order.getStatus();
        Set<String> allowed = VALID_TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(status)) {
            throw new IllegalStateException("Invalid status transition: " + current + " -> " + status);
        }

        // On CANCELLED: restore stock idempotently (state machine guarantees this runs once)
        if ("CANCELLED".equals(status)) {
            restoreStockForOrder(order);
        }

        long now = Instant.now().getEpochSecond();
        order.setStatus(status);
        order.setUpdatedAt(now);

        if (order.getStatusHistory() == null) {
            order.setStatusHistory(new ArrayList<>());
        }
        order.getStatusHistory().add(PFLStatusHistoryEntry.builder()
            .status(status)
            .at(now)
            .note(note)
            .build());

        return orderMapper.toDTO(orderRepository.save(order));
    }

    // ─── helpers ───────────────────────────────────────────────────────────────

    private static double parseExchangeRate(ConfigurationDTO dto, double defaultValue) {
        if (dto == null || dto.getValue() == null) return defaultValue;
        try { return Double.parseDouble(dto.getValue()); }
        catch (NumberFormatException e) { return defaultValue; }
    }

    /**
     * Returns the next sequential order number for the given year.
     * Counter key: "order-{year}" in pflCounters collection.
     * First call for a year: initializes seq to orderSeqStart via $setOnInsert, then increments.
     * Subsequent calls: increments the existing seq atomically.
     */
    private long nextOrderSeq(int year) {
        String counterId = "order-" + year;
        // Ensure counter exists with seqStart as the initial value (no-op if already exists)
        mongoTemplate.upsert(
            query(where("_id").is(counterId)),
            new Update().setOnInsert("seq", (long) appPofilProperties.orderSeqStart()),
            PFLCounterDAO.class
        );
        // Atomically increment and return the new value
        PFLCounterDAO counter = mongoTemplate.findAndModify(
            query(where("_id").is(counterId)),
            new Update().inc("seq", 1L),
            FindAndModifyOptions.options().returnNew(true),
            PFLCounterDAO.class
        );
        if (counter == null) {
            throw new RuntimeException("Failed to generate order sequence for year " + year);
        }
        return counter.getSeq();
    }

    /**
     * Compensating rollback: increments stock and restores adminStatus=FOR_SALE
     * for each item that was successfully reserved.
     */
    private void rollbackReservations(List<PFLOrderItemDTO> reservedItems) {
        for (PFLOrderItemDTO item : reservedItems) {
            if (item.getPofilId() == null || item.getQuantity() == null) continue;
            mongoTemplate.updateFirst(
                query(where("pofilId").is(item.getPofilId())),
                new Update()
                    .inc("stock", item.getQuantity())
                    .set("adminStatus", "FOR_SALE")
                    .unset("soldAt")
                    .unset("soldOrderNumber"),
                PFLProductDAO.class
            );
        }
    }

    /**
     * Restores stock when an order is CANCELLED.
     * Idempotency is guaranteed by the state machine (CANCELLED is a terminal state).
     */
    private void restoreStockForOrder(PFLOrderDAO order) {
        if (order.getItems() == null) return;
        for (PFLOrderItemDAO item : order.getItems()) {
            if (item.getPofilId() == null || item.getQuantity() == null) continue;
            mongoTemplate.updateFirst(
                query(where("pofilId").is(item.getPofilId())),
                new Update()
                    .inc("stock", item.getQuantity())
                    .set("adminStatus", "FOR_SALE")
                    .unset("soldAt")
                    .unset("soldOrderNumber"),
                PFLProductDAO.class
            );
        }
    }

    /**
     * Calculates the effective item price: applies percentage discount if > 0,
     * rounds to 2 decimal places (HALF_UP).
     */
    static double calculateItemPrice(PFLProductDAO product) {
        BigDecimal base = BigDecimal.valueOf(product.getPrice());
        if (product.getDiscount() != null && product.getDiscount() > 0) {
            BigDecimal factor = BigDecimal.valueOf(100 - product.getDiscount())
                .divide(BigDecimal.valueOf(100));
            return base.multiply(factor).setScale(2, RoundingMode.HALF_UP).doubleValue();
        }
        return base.setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    // ─── other endpoints (unchanged logic) ────────────────────────────────────

    @Override
    public PFLOrderPageDTO getOrders(int page, int size, String status) {
        PageRequest pageable = PageRequest.of(page, size);
        Page<PFLOrderDAO> result = (status != null && !status.isBlank())
            ? orderRepository.findByStatusOrderByCreatedAtDesc(status, pageable)
            : orderRepository.findAllByOrderByCreatedAtDesc(pageable);

        List<PFLOrderDTO> items = result.getContent().stream()
            .map(orderMapper::toDTO)
            .collect(Collectors.toList());

        return PFLOrderPageDTO.builder()
            .items(items)
            .total(result.getTotalElements())
            .build();
    }

    @Override
    public Optional<PFLOrderDTO> getOrderByNumber(String orderNumber) {
        return orderRepository.findByOrderNumber(orderNumber)
            .map(orderMapper::toDTO);
    }

    @Override
    public PFLOrderDTO completeOrder(String orderNumber) {
        PFLOrderDAO order = orderRepository.findByOrderNumber(orderNumber)
            .orElseThrow(() -> new RuntimeException("Order not found: " + orderNumber));

        if (order.getItems() != null) {
            for (PFLOrderItemDAO item : order.getItems()) {
                if (item.getPofilId() != null) {
                    productRepository.findByPofilId(item.getPofilId()).ifPresent(product -> {
                        product.setAdminStatus("SOLD");
                        productRepository.save(product);
                    });
                }
            }
        }

        long now = Instant.now().getEpochSecond();
        order.setStatus("DELIVERED");
        order.setUpdatedAt(now);
        return orderMapper.toDTO(orderRepository.save(order));
    }

    @Override
    public List<PFLShippingOptionDTO> getShippingOptions() {
        return SHIPPING_OPTIONS;
    }

    @Override
    public List<PFLPaymentOptionDTO> getPaymentOptions() {
        return PAYMENT_OPTIONS;
    }
}
