package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import cz.antik.newsletter.model.pofil.dao.PFLCounterDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dao.PFLShippingCountryEntry;
import cz.antik.newsletter.model.pofil.dao.PFLShippingConfigDAO;
import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;
import cz.antik.newsletter.model.pofil.dto.PFLProductDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import cz.antik.newsletter.repository.pofil.PFLProductRepository;
import cz.antik.newsletter.repository.pofil.PFLShippingConfigRepository;
import cz.antik.newsletter.runner.pofil.PFLShippingConfigRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Integration tests for PFLOrderServiceImpl using real MongoDB via Testcontainers.
 * Requires Docker to be running. Run with: mvn test -Dgroups=integration
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Tag("integration")
class PFLOrderServiceImplIntegrationTest {

    @Container
    @ServiceConnection
    static MongoDBContainer mongoDBContainer = new MongoDBContainer("mongo:7");

    /** Fixed 2026 instant — 1 June 2026 noon Prague time (year=2026 in Europe/Prague). */
    private static final Instant INSTANT_2026 = Instant.parse("2026-06-01T10:00:00Z");
    /** Fixed 2027 instant — 1 January 2027 00:00:00 Prague time (year=2027). */
    private static final Instant INSTANT_2027 = Instant.parse("2026-12-31T23:00:00Z"); // 00:00:00 CET
    /** Fixed 31 Dec 2026 23:59:59 Prague time — still year 2026. */
    private static final Instant INSTANT_2026_LAST_SECOND = Instant.parse("2026-12-31T22:59:59Z"); // 23:59:59 CET
    private static final ZoneId PRAGUE = ZoneId.of("Europe/Prague");

    @MockitoBean
    Clock clock;

    @Autowired PFLOrderService orderService;
    @Autowired PFLProductRepository productRepository;
    @Autowired PFLOrderRepository orderRepository;
    @Autowired MongoTemplate mongoTemplate;
    @Autowired PFLShippingConfigRepository shippingConfigRepository;
    @Autowired PFLShippingConfigRunner shippingConfigRunner;
    @Autowired PFLProductService productService;

    @BeforeEach
    void setUp() {
        mongoTemplate.dropCollection(PFLProductDAO.class);
        mongoTemplate.dropCollection(PFLOrderDAO.class);
        mongoTemplate.dropCollection(PFLCounterDAO.class);
        // Default: stable 2026 clock so existing tests continue to use old number format
        when(clock.instant()).thenReturn(INSTANT_2026);
        when(clock.getZone()).thenReturn(PRAGUE);
    }

    // ─── helpers ────────────────────────────────────────────────────────────

    private PFLProductDAO savedProduct(int pofilId, int stock) {
        PFLProductDAO p = new PFLProductDAO();
        p.setPofilId(pofilId);
        p.setIdent(pofilId * 10);
        p.setTitle("Test " + pofilId);
        p.setPrice(10.0);
        p.setDiscount(0);
        p.setStock(stock);
        p.setAdminStatus("FOR_SALE");
        p.setImageFrontUrl("http://img/" + pofilId);
        return productRepository.save(p);
    }

    private PFLCreateOrderRequest orderRequest(Integer... pofilIds) {
        List<PFLOrderItemDTO> items = Arrays.stream(pofilIds)
            .map(id -> PFLOrderItemDTO.builder().pofilId(id).quantity(1).build())
            .collect(Collectors.toList());
        return PFLCreateOrderRequest.builder()
            .customerName("Test")
            .customerEmail("test@test.com")
            .customerPhone("123456789")
            .billingStreet("Hlavní 1")
            .billingCity("Praha")
            .billingZip("11000")
            .billingCountry("CZ")
            .items(items)
            .shippingOptionId(1)
            .paymentOptionId(2)
            .termsAccepted(true)
            .build();
    }

    private PFLCreateOrderRequest orderRequestQty(int pofilId, int qty) {
        return PFLCreateOrderRequest.builder()
            .customerName("Test")
            .customerEmail("test@test.com")
            .customerPhone("123456789")
            .billingStreet("Hlavní 1")
            .billingCity("Praha")
            .billingZip("11000")
            .billingCountry("CZ")
            .items(List.of(PFLOrderItemDTO.builder().pofilId(pofilId).quantity(qty).build()))
            .shippingOptionId(1)
            .paymentOptionId(2)
            .termsAccepted(true)
            .build();
    }

    // ─── existing tests ──────────────────────────────────────────────────────

    /**
     * Two concurrent orders for the same product (stock=1):
     * exactly one must succeed, one must get 409; stock=0, adminStatus=SOLD.
     */
    @Test
    void concurrentOrders_onlyOneShouldSucceed() throws InterruptedException {
        savedProduct(1, 1);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch  = new CountDownLatch(2);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        for (int i = 0; i < 2; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    orderService.createOrder(orderRequest(1));
                    successCount.incrementAndGet();
                } catch (PFLOrderValidationException e) {
                    failureCount.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        PFLProductDAO product = productRepository.findByPofilId(1).orElseThrow();
        assertThat(product.getStock()).isEqualTo(0);
        assertThat(product.getAdminStatus()).isEqualTo("SOLD");
    }

    /**
     * Cancelling an order restores stock to FOR_SALE.
     * A second cancel must be rejected (409) without modifying stock again.
     */
    @Test
    void cancel_restoresStock_doubleCancel_rejected() {
        savedProduct(2, 1);

        PFLOrderDTO order = orderService.createOrder(orderRequest(2));
        assertThat(productRepository.findByPofilId(2).get().getStock()).isEqualTo(0);
        assertThat(productRepository.findByPofilId(2).get().getAdminStatus()).isEqualTo("SOLD");

        orderService.updateStatus(order.getOrderNumber(), "CANCELLED", null);
        assertThat(productRepository.findByPofilId(2).get().getStock()).isEqualTo(1);
        assertThat(productRepository.findByPofilId(2).get().getAdminStatus()).isEqualTo("FOR_SALE");

        assertThatThrownBy(() -> orderService.updateStatus(order.getOrderNumber(), "CANCELLED", null))
            .isInstanceOf(IllegalStateException.class);

        assertThat(productRepository.findByPofilId(2).get().getStock()).isEqualTo(1);
    }

    /**
     * Two-item order where the second item is unavailable:
     * first item's stock must be restored, no order saved.
     */
    @Test
    void partialFailure_firstItemStockRestored_orderNotSaved() {
        savedProduct(3, 1);

        assertThatThrownBy(() -> orderService.createOrder(orderRequest(3, 4)))
            .isInstanceOf(PFLOrderValidationException.class)
            .satisfies(e -> assertThat(((PFLOrderValidationException) e).getUnavailablePofilIds())
                .containsExactly(4));

        assertThat(productRepository.findByPofilId(3).get().getStock()).isEqualTo(1);
        assertThat(productRepository.findByPofilId(3).get().getAdminStatus()).isEqualTo("FOR_SALE");
        assertThat(orderRepository.count()).isEqualTo(0);
    }

    /**
     * Invalid status transition (DELIVERED → PENDING) must throw and leave order unchanged.
     */
    @Test
    void invalidTransition_throwsAndLeavesOrderUnchanged() {
        savedProduct(5, 1);
        PFLOrderDTO order = orderService.createOrder(orderRequest(5));

        orderService.updateStatus(order.getOrderNumber(), "CONFIRMED",  null);
        orderService.updateStatus(order.getOrderNumber(), "SHIPPED",    null);
        orderService.updateStatus(order.getOrderNumber(), "DELIVERED",  null);

        assertThatThrownBy(() -> orderService.updateStatus(order.getOrderNumber(), "PENDING", null))
            .isInstanceOf(IllegalStateException.class);

        assertThat(orderRepository.findByOrderNumber(order.getOrderNumber()).get().getStatus())
            .isEqualTo("DELIVERED");
    }

    /**
     * Three sequential orders must get consecutive year-prefixed numbers.
     * variableSymbol must equal orderNumber (all digits).
     *
     * NOTE: gaps in variableSymbol are acceptable when reservations fail (seq is allocated
     * before reservation, so a failed reservation leaves a gap). This is intentional.
     */
    @Test
    void sequentialOrders_haveConsecutiveNumbersAndVariableSymbol() {
        savedProduct(10, 1);
        savedProduct(11, 1);
        savedProduct(12, 1);

        // Clock is mocked to 2026-06-01 → old format YYYYNNNNN
        PFLOrderDTO o1 = orderService.createOrder(orderRequest(10));
        PFLOrderDTO o2 = orderService.createOrder(orderRequest(11));
        PFLOrderDTO o3 = orderService.createOrder(orderRequest(12));

        assertThat(o1.getOrderNumber()).isEqualTo("202600001");
        assertThat(o2.getOrderNumber()).isEqualTo("202600002");
        assertThat(o3.getOrderNumber()).isEqualTo("202600003");

        assertThat(o1.getVariableSymbol()).matches("\\d+").isEqualTo(o1.getOrderNumber());
        assertThat(o2.getVariableSymbol()).matches("\\d+").isEqualTo(o2.getOrderNumber());
        assertThat(o3.getVariableSymbol()).matches("\\d+").isEqualTo(o3.getOrderNumber());

        assertThat(o1.getOrderNumber()).hasSizeLessThanOrEqualTo(10);
    }

    /**
     * 20 concurrent orders (each for a distinct product) must all succeed
     * and receive 20 unique order numbers with no gaps (seq 1..20).
     */
    @Test
    void concurrentOrders_20unique_noGaps() throws InterruptedException {
        int n = 20;
        for (int i = 100; i < 100 + n; i++) {
            savedProduct(i, 1);
        }

        Set<String> orderNumbers = ConcurrentHashMap.newKeySet();
        AtomicInteger successCount = new AtomicInteger(0);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch  = new CountDownLatch(n);

        ExecutorService executor = Executors.newFixedThreadPool(n);
        for (int i = 100; i < 100 + n; i++) {
            final int pofilId = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    PFLOrderDTO order = orderService.createOrder(orderRequest(pofilId));
                    orderNumbers.add(order.getOrderNumber());
                    successCount.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (Exception e) {
                    // unexpected
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(n);
        assertThat(orderNumbers).hasSize(n);

        orderNumbers.forEach(num -> {
            assertThat(num).matches("\\d+");
            assertThat(num).hasSizeLessThanOrEqualTo(10);
        });

        // Clock is mocked to 2026 → old format "2026NNNNN": year prefix is 4 digits
        Set<Long> expectedSeqs = IntStream.rangeClosed(1, n)
            .mapToObj(Long::valueOf)
            .collect(Collectors.toSet());
        Set<Long> actualSeqs = orderNumbers.stream()
            .map(num -> Long.parseLong(num.substring(4))) // skip "2026" prefix
            .collect(Collectors.toSet());
        assertThat(actualSeqs).isEqualTo(expectedSeqs);
    }

    // ─── new tests ───────────────────────────────────────────────────────────

    /**
     * Two concurrent CANCELLED attempts on the same PENDING order:
     * stock must be restored exactly once (+1), second cancel must get 409.
     */
    @Test
    void concurrentCancel_stockRestoredOnce_secondGets409() throws InterruptedException {
        savedProduct(200, 1);
        PFLOrderDTO order = orderService.createOrder(orderRequest(200));

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch  = new CountDownLatch(2);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        for (int i = 0; i < 2; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    orderService.updateStatus(order.getOrderNumber(), "CANCELLED", null);
                    successCount.incrementAndGet();
                } catch (IllegalStateException e) {
                    conflictCount.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);

        // Stock restored exactly once
        PFLProductDAO product = productRepository.findByPofilId(200).orElseThrow();
        assertThat(product.getStock()).isEqualTo(1);
        assertThat(product.getAdminStatus()).isEqualTo("FOR_SALE");
    }

    /**
     * Cancel an order for a product whose soldOrderNumber has been changed by an admin
     * (simulating a product being reassigned). Stock must NOT be restored.
     */
    @Test
    void cancel_productReassigned_stockUnchanged() {
        savedProduct(201, 1);
        PFLOrderDTO order = orderService.createOrder(orderRequest(201));

        // Admin changes the soldOrderNumber to a different order (simulates reassignment)
        mongoTemplate.updateFirst(
            org.springframework.data.mongodb.core.query.Query.query(
                org.springframework.data.mongodb.core.query.Criteria.where("pofilId").is(201)),
            new org.springframework.data.mongodb.core.query.Update()
                .set("soldOrderNumber", "DIFFERENT_ORDER")
                .unset("reservedOrderNumber"),
            PFLProductDAO.class);

        int stockBefore = productRepository.findByPofilId(201).get().getStock();

        orderService.updateStatus(order.getOrderNumber(), "CANCELLED", null);

        // Stock must remain unchanged because the product no longer belongs to this order
        assertThat(productRepository.findByPofilId(201).get().getStock()).isEqualTo(stockBefore);
    }

    /**
     * completeOrder from CANCELLED must throw 409 (CANCELLED is a terminal state).
     */
    @Test
    void completeOrder_fromCancelled_throws409() {
        savedProduct(202, 1);
        PFLOrderDTO order = orderService.createOrder(orderRequest(202));
        orderService.updateStatus(order.getOrderNumber(), "CANCELLED", null);

        assertThatThrownBy(() -> orderService.completeOrder(order.getOrderNumber()))
            .isInstanceOf(IllegalStateException.class);
    }

    /**
     * updateStatus with missing "status" field (null) → IllegalArgumentException → 400.
     */
    @Test
    void updateStatus_nullStatus_throwsIllegalArgument() {
        assertThatThrownBy(() -> orderService.updateStatus("ANY", null, null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * getOrderByNumber for a non-existent order number returns empty Optional (controller → 404).
     * updateStatus on non-existent order → PFLNotFoundException → 404.
     */
    @Test
    void nonExistentOrder_updateStatus_throwsPFLNotFoundException() {
        assertThatThrownBy(() -> orderService.updateStatus("NONEXISTENT", "CONFIRMED", null))
            .isInstanceOf(PFLNotFoundException.class);
    }

    // ─── multiple quantity (Part A) ───────────────────────────────────────────

    /** qty=3 on stock=5 → stock=2, FOR_SALE. */
    @Test
    void multiQty_partialStock_remainsForSale() {
        savedProduct(300, 5);
        PFLOrderDTO order = orderService.createOrder(orderRequestQty(300, 3));
        assertThat(order.getItems().get(0).getQuantity()).isEqualTo(3);
        PFLProductDAO p = productRepository.findByPofilId(300).orElseThrow();
        assertThat(p.getStock()).isEqualTo(2);
        assertThat(p.getAdminStatus()).isEqualTo("FOR_SALE");
    }

    /** qty=5 on stock=5 → stock=0, SOLD. */
    @Test
    void multiQty_exactStock_becomesSold() {
        savedProduct(301, 5);
        orderService.createOrder(orderRequestQty(301, 5));
        PFLProductDAO p = productRepository.findByPofilId(301).orElseThrow();
        assertThat(p.getStock()).isEqualTo(0);
        assertThat(p.getAdminStatus()).isEqualTo("SOLD");
    }

    // ─── priceCzk se nesmí ztratit při zápisech do pflProducts ───────────────

    private PFLProductDAO savedProductWithPriceCzk(int pofilId, int stock, Long priceCzk) {
        PFLProductDAO p = savedProduct(pofilId, stock);
        p.setPriceCzk(priceCzk);
        return productRepository.save(p);
    }

    /** Admin PATCH (patchVatIncluded) ukládá celý dokument přes save() → priceCzk zůstane. */
    @Test
    void priceCzk_preservedByPatchVatIncluded() {
        savedProductWithPriceCzk(700, 1, 54L);

        PFLProductDTO dto = productService.patchVatIncluded(700, true);

        PFLProductDAO p = productRepository.findByPofilId(700).orElseThrow();
        assertThat(p.getVatIncluded()).isTrue();
        assertThat(p.getPriceCzk()).isEqualTo(54L);
        assertThat(p.getPrice()).isEqualTo(10.0);
        assertThat(dto.getPriceCzk()).isEqualTo(54L);
    }

    /** Prodej přes objednávku (SOLD) i storno (vrácení skladu) zachovají priceCzk. */
    @Test
    void priceCzk_preservedBySoldAndCancel() {
        savedProductWithPriceCzk(701, 1, 54L);

        PFLOrderDTO order = orderService.createOrder(orderRequest(701));
        PFLProductDAO sold = productRepository.findByPofilId(701).orElseThrow();
        assertThat(sold.getAdminStatus()).isEqualTo("SOLD");
        assertThat(sold.getPriceCzk()).isEqualTo(54L);
        assertThat(sold.getPrice()).isEqualTo(10.0);

        orderService.updateStatus(order.getOrderNumber(), "CANCELLED", null);
        PFLProductDAO restored = productRepository.findByPofilId(701).orElseThrow();
        assertThat(restored.getAdminStatus()).isEqualTo("FOR_SALE");
        assertThat(restored.getPriceCzk()).isEqualTo(54L);
    }

    /** qty=6 on stock=5 → 409 with availableStock. */
    @Test
    void multiQty_exceedsStock_409_withAvailableStock() {
        savedProduct(302, 5);
        assertThatThrownBy(() -> orderService.createOrder(orderRequestQty(302, 6)))
            .isInstanceOf(PFLOrderValidationException.class)
            .satisfies(e -> {
                PFLOrderValidationException ex = (PFLOrderValidationException) e;
                assertThat(ex.getUnavailablePofilIds()).containsExactly(302);
                assertThat(ex.getAvailableStock()).containsEntry(302, 5);
            });
        // stock unchanged
        assertThat(productRepository.findByPofilId(302).get().getStock()).isEqualTo(5);
    }

    /**
     * Two orders on the same product (stock=10): A takes qty=2, B takes qty=1.
     * Cancel A → stock 9 (reservedOrders no longer contains A's number).
     * Cancel B → stock 10 (reservedOrders empty).
     */
    @Test
    void multiQty_twoOrders_cancelEachRestoresCorrectQty() {
        savedProduct(303, 10);

        PFLOrderDTO orderA = orderService.createOrder(orderRequestQty(303, 2));
        PFLOrderDTO orderB = orderService.createOrder(orderRequestQty(303, 1));
        assertThat(productRepository.findByPofilId(303).get().getStock()).isEqualTo(7);

        // Cancel A → stock should go from 7 to 9
        orderService.updateStatus(orderA.getOrderNumber(), "CANCELLED", null);
        PFLProductDAO afterCancelA = productRepository.findByPofilId(303).orElseThrow();
        assertThat(afterCancelA.getStock()).isEqualTo(9);
        assertThat(afterCancelA.getAdminStatus()).isEqualTo("FOR_SALE");
        assertThat(afterCancelA.getReservedOrders()).doesNotContain(orderA.getOrderNumber());

        // Cancel B → stock should go from 9 to 10
        orderService.updateStatus(orderB.getOrderNumber(), "CANCELLED", null);
        PFLProductDAO afterCancelB = productRepository.findByPofilId(303).orElseThrow();
        assertThat(afterCancelB.getStock()).isEqualTo(10);
        assertThat(afterCancelB.getReservedOrders()).doesNotContain(orderB.getOrderNumber());
    }

    // ─── shipping config (Part C) ─────────────────────────────────────────────

    /**
     * createOrder with billingCountry="ZZ" (not in seeded config) and shippingOptionId=2
     * → PFLShippingNotAvailableException; product stock must not be touched.
     */
    @Test
    void createOrder_unknownCountryWithNonPickupShipping_throwsShippingNotAvailable() {
        savedProduct(400, 1);
        PFLCreateOrderRequest req = PFLCreateOrderRequest.builder()
            .customerName("Test")
            .customerEmail("test@test.com")
            .customerPhone("123456789")
            .billingStreet("Hlavní 1")
            .billingCity("Praha")
            .billingZip("11000")
            .billingCountry("ZZ")
            .items(List.of(PFLOrderItemDTO.builder().pofilId(400).quantity(1).build()))
            .shippingOptionId(2)
            .paymentOptionId(1)
            .termsAccepted(true)
            .build();

        assertThatThrownBy(() -> orderService.createOrder(req))
            .isInstanceOf(PFLShippingNotAvailableException.class);

        // Stock must be untouched — the exception is thrown before any reservation
        assertThat(productRepository.findByPofilId(400).get().getStock()).isEqualTo(1);
    }

    /**
     * createOrder with billingCountry="ZZ" and shippingOptionId=1 (personal pickup) succeeds.
     * Method 1 is always free and skips the config lookup entirely.
     */
    @Test
    void createOrder_unknownCountry_personalPickup_succeeds() {
        savedProduct(401, 1);
        PFLCreateOrderRequest req = PFLCreateOrderRequest.builder()
            .customerName("Test")
            .customerEmail("test@test.com")
            .customerPhone("123456789")
            .billingStreet("Hlavní 1")
            .billingCity("Praha")
            .billingZip("11000")
            .billingCountry("ZZ")
            .items(List.of(PFLOrderItemDTO.builder().pofilId(401).quantity(1).build()))
            .shippingOptionId(1)
            .paymentOptionId(2)
            .termsAccepted(true)
            .build();

        PFLOrderDTO order = orderService.createOrder(req);
        assertThat(order.getShippingCost()).isEqualTo(0.0);
        assertThat(productRepository.findByPofilId(401).get().getStock()).isEqualTo(0);
    }

    /**
     * getShippingOptions("DE") returns rates from the seeded config (ratesCzk: method2=59 Kč;
     * method 3 = cenné psaní je jen pro CZ, takže v DE chybí).
     */
    @Test
    void getShippingOptions_DE_returnsConfiguredRates() {
        List<PFLShippingOptionDTO> options = orderService.getShippingOptions("DE");
        assertThat(options).extracting(PFLShippingOptionDTO::getId).containsExactly(1, 2);
        PFLShippingOptionDTO method2 = options.stream()
            .filter(o -> o.getId() == 2).findFirst().orElseThrow();
        assertThat(method2.getCostCzk()).isEqualTo(59L);
        assertThat(method2.getCost()).isEqualTo(3.0); // 59 / 27 = 2,19 → 3
    }

    /**
     * PFLShippingConfigRunner is idempotent: running it again when the config already exists
     * must not modify the document.
     */
    @Test
    void shippingConfigRunner_runTwice_configUnchanged() throws Exception {
        // Config seeded at startup — 6 countries
        int originalCount = shippingConfigRepository.findById("default")
            .map(c -> c.getCountries().size()).orElse(0);
        assertThat(originalCount).isEqualTo(6);

        shippingConfigRunner.run(null); // no-op second call

        int afterCount = shippingConfigRepository.findById("default")
            .map(c -> c.getCountries().size()).orElse(0);
        assertThat(afterCount).isEqualTo(6);
    }

    /**
     * Legacy product: has only reservedOrderNumber (no reservedOrders list) — simulates old data.
     * Cancellation must still restore stock.
     */
    @Test
    void legacyProduct_onlyReservedOrderNumber_cancelRestoresStock() {
        // Create product manually with legacy reservedOrderNumber
        PFLProductDAO legacy = new PFLProductDAO();
        legacy.setPofilId(304);
        legacy.setIdent(3040);
        legacy.setTitle("Legacy");
        legacy.setPrice(10.0);
        legacy.setDiscount(0);
        legacy.setStock(0);
        legacy.setAdminStatus("SOLD");
        legacy.setImageFrontUrl("http://img/304");
        productRepository.save(legacy);

        // Manually create order and set legacy reservedOrderNumber
        PFLOrderDTO order = orderService.createOrder(orderRequest(304));
        // After createOrder the product has both reservedOrders AND reservedOrderNumber.
        // Simulate legacy by removing reservedOrders and keeping only reservedOrderNumber.
        mongoTemplate.updateFirst(
            org.springframework.data.mongodb.core.query.Query.query(
                org.springframework.data.mongodb.core.query.Criteria.where("pofilId").is(304)),
            new org.springframework.data.mongodb.core.query.Update()
                .unset("reservedOrders"),
            PFLProductDAO.class);

        int stockBefore = productRepository.findByPofilId(304).get().getStock(); // 0 (SOLD)

        // Cancel → should restore stock via legacy reservedOrderNumber guard
        orderService.updateStatus(order.getOrderNumber(), "CANCELLED", null);

        PFLProductDAO restored = productRepository.findByPofilId(304).orElseThrow();
        assertThat(restored.getStock()).isEqualTo(stockBefore + 1);
        assertThat(restored.getAdminStatus()).isEqualTo("FOR_SALE");
        assertThat(restored.getReservedOrderNumber()).isNull();
    }

    // ─── year-boundary & new format (feat/cisla-objednavek-2027) ─────────────────

    /**
     * On 31 Dec 2026 23:59:59 CET the old format is still used (year = 2026).
     * On 1 Jan 2027 00:00:00 CET the new format kicks in (year = 2027).
     * Counter order-2027 is freshly initialised to 1 on the first order.
     */
    @Test
    void yearBoundary_lastSecondOf2026_usesOldFormat_firstSecondOf2027_usesNewFormat() {
        savedProduct(500, 2);

        // 31 Dec 2026 23:59:59 CET → year 2026 → old format
        when(clock.instant()).thenReturn(INSTANT_2026_LAST_SECOND);
        when(clock.getZone()).thenReturn(PRAGUE);
        PFLOrderDTO orderIn2026 = orderService.createOrder(orderRequest(500));
        assertThat(orderIn2026.getOrderNumber()).startsWith("2026");
        assertThat(orderIn2026.getOrderNumber()).matches("\\d{9}"); // 4-digit year + 5-digit seq
        assertThat(orderIn2026.getVariableSymbol()).isEqualTo(orderIn2026.getOrderNumber());

        // 1 Jan 2027 00:00:00 CET → year 2027 → new format 1027NNNNN
        when(clock.instant()).thenReturn(INSTANT_2027);
        PFLOrderDTO orderIn2027 = orderService.createOrder(orderRequest(500));
        assertThat(orderIn2027.getOrderNumber()).isEqualTo("102700001");
        assertThat(orderIn2027.getVariableSymbol()).isEqualTo("102700001");

        // Verify counter order-2027 was initialised to 1
        cz.antik.newsletter.model.pofil.dao.PFLCounterDAO counter2027 = mongoTemplate.findById(
            "order-2027", cz.antik.newsletter.model.pofil.dao.PFLCounterDAO.class);
        assertThat(counter2027).isNotNull();
        assertThat(counter2027.getSeq()).isEqualTo(1L);
    }

    /**
     * 50 concurrent orders in year 2027 must all receive unique seq values 1..50
     * and all order numbers must be unique and in the new format.
     */
    @Test
    @Tag("integration")
    void concurrentOrders_50_year2027_uniqueNewFormatNumbers() throws InterruptedException {
        int n = 50;
        for (int i = 600; i < 600 + n; i++) {
            savedProduct(i, 1);
        }

        // Switch to 2027
        when(clock.instant()).thenReturn(INSTANT_2027);

        Set<String> orderNumbers = ConcurrentHashMap.newKeySet();
        AtomicInteger successCount = new AtomicInteger(0);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch  = new CountDownLatch(n);

        ExecutorService executor = Executors.newFixedThreadPool(n);
        for (int i = 600; i < 600 + n; i++) {
            final int pofilId = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    PFLOrderDTO order = orderService.createOrder(orderRequest(pofilId));
                    orderNumbers.add(order.getOrderNumber());
                    successCount.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (Exception ignored) {
                    // unexpected — counted below
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(n);
        assertThat(orderNumbers).hasSize(n); // all unique

        // Every number must be digits-only, ≤ 10 chars, start with "1027" (not "20" or "0")
        orderNumbers.forEach(num -> {
            assertThat(num).matches("\\d+");
            assertThat(num).hasSizeLessThanOrEqualTo(10);
            assertThat(num).startsWith("1027");
        });

        // Seq values extracted: "1027NNNNN" → seq is last 5 chars (1..50, all distinct)
        Set<Long> expectedSeqs = IntStream.rangeClosed(1, n).mapToObj(Long::valueOf).collect(Collectors.toSet());
        Set<Long> actualSeqs = orderNumbers.stream()
            .map(num -> Long.parseLong(num.substring(4))) // skip "1027"
            .collect(Collectors.toSet());
        assertThat(actualSeqs).isEqualTo(expectedSeqs);
    }

    // ─── getOrders search (q parameter) ──────────────────────────────────────────

    /**
     * q=digits → prefix search on orderNumber.
     * q=text   → case-insensitive search in customerName and customerEmail.
     * Combining q with status filter works correctly.
     */
    @Test
    void getOrders_q_searchByOrderNumber_andByName() {
        savedProduct(700, 3);
        savedProduct(701, 1);
        savedProduct(702, 1);

        // Create two 2026 orders (clock already set to 2026 in setUp)
        PFLOrderDTO o2026a = orderService.createOrder(orderRequestCustomer(700, "Novák Jan", "jan@example.com"));
        PFLOrderDTO o2026b = orderService.createOrder(orderRequestCustomer(700, "Nováková Eva", "eva@example.com"));

        // Create one 2027 order
        when(clock.instant()).thenReturn(INSTANT_2027);
        PFLOrderDTO o2027 = orderService.createOrder(orderRequestCustomer(701, "Jiří Pospíšil", "jiri@example.com"));

        // Reset clock to 2026 (doesn't affect query tests)
        when(clock.instant()).thenReturn(INSTANT_2026);

        // q="1027" → only the 2027 order
        cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO result1027 =
            orderService.getOrders(0, 30, null, "1027");
        assertThat(result1027.getTotal()).isEqualTo(1);
        assertThat(result1027.getItems().get(0).getOrderNumber()).isEqualTo(o2027.getOrderNumber());

        // q="2026000" → both 2026 orders (their numbers start with "2026000")
        cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO result2026 =
            orderService.getOrders(0, 30, null, "2026000");
        assertThat(result2026.getTotal()).isEqualTo(2);

        // q="novák" → case-insensitive match on customerName → 2 results
        cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO resultNovak =
            orderService.getOrders(0, 30, null, "novák");
        assertThat(resultNovak.getTotal()).isEqualTo(2);

        // q="pospíšil" → 1 result
        cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO resultPospisil =
            orderService.getOrders(0, 30, null, "pospíšil");
        assertThat(resultPospisil.getTotal()).isEqualTo(1);

        // q="xyz" → 0 results
        cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO resultXyz =
            orderService.getOrders(0, 30, null, "xyz");
        assertThat(resultXyz.getTotal()).isEqualTo(0);

        // No q → all 3 orders
        cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO resultAll =
            orderService.getOrders(0, 30, null, null);
        assertThat(resultAll.getTotal()).isEqualTo(3);
    }

    // ─── helper: order request with custom customer fields ────────────────────────

    private PFLCreateOrderRequest orderRequestCustomer(int pofilId, String name, String email) {
        return PFLCreateOrderRequest.builder()
            .customerName(name)
            .customerEmail(email)
            .customerPhone("123456789")
            .billingStreet("Hlavní 1")
            .billingCity("Praha")
            .billingZip("11000")
            .billingCountry("CZ")
            .items(List.of(PFLOrderItemDTO.builder().pofilId(pofilId).quantity(1).build()))
            .shippingOptionId(1)
            .paymentOptionId(2)
            .termsAccepted(true)
            .build();
    }

    // ─── objednávka v Kč (kurz EUR_CZK chybí → výchozí 27) ───────────────────

    private void savedProductCzk(int pofilId, int stock, Double price, Long priceCzk, Integer discount) {
        PFLProductDAO p = savedProduct(pofilId, stock);
        p.setPrice(price);
        p.setPriceCzk(priceCzk);
        p.setDiscount(discount);
        productRepository.save(p);
    }

    /** Dočasně nahradí shipping config a po testu vrátí seed (ostatní testy s ním počítají). */
    private void withShippingConfig(PFLShippingCountryEntry country, Runnable body) {
        var original = shippingConfigRepository.findById("default").orElseThrow();
        try {
            shippingConfigRepository.save(PFLShippingConfigDAO.builder()
                .id("default").countries(List.of(country)).build());
            body.run();
        } finally {
            shippingConfigRepository.save(original);
        }
    }

    private PFLCreateOrderRequest czkRequest(int pofilId, int qty, int shippingId, int paymentId) {
        PFLCreateOrderRequest r = orderRequestQty(pofilId, qty);
        r.setShippingOptionId(shippingId);
        r.setPaymentOptionId(paymentId);
        return r;
    }

    @Test
    void czk_a_priceCzk55_ratesCzk110() {
        savedProductCzk(800, 1, 2.04, 55L, 0);
        withShippingConfig(PFLShippingCountryEntry.builder()
                .code("CZ").name("CZ").enabled(true).ratesCzk(new HashMap<>(Map.of("2", 110L))).build(),
            () -> {
                PFLOrderDTO o = orderService.createOrder(czkRequest(800, 1, 2, 1));
                assertThat(o.getItems().get(0).getPriceCzk()).isEqualTo(55L);
                assertThat(o.getItems().get(0).getPrice()).isEqualTo(3.0);
                assertThat(o.getSubtotalCzk()).isEqualTo(55L);
                assertThat(o.getSubtotal()).isEqualTo(3.0);
                assertThat(o.getShippingCostCzk()).isEqualTo(110L);
                assertThat(o.getShippingCost()).isEqualTo(5.0);
                assertThat(o.getTotalCzk()).isEqualTo(165L);
                assertThat(o.getTotal()).isEqualTo(8.0);
                assertThat(o.getCurrency()).isEqualTo("CZK");
                assertThat(o.getExchangeRateEurCzk()).isEqualTo(27.0);
            });
    }

    @Test
    void czk_b_twoTimes54_legacyEurShippingFallback() {
        savedProductCzk(801, 2, 2.0, 54L, 0);
        withShippingConfig(PFLShippingCountryEntry.builder()
                .code("CZ").name("CZ").enabled(true).rates(new HashMap<>(Map.of("2", 4.0))).build(),
            () -> {
                PFLOrderDTO o = orderService.createOrder(czkRequest(801, 2, 2, 1));
                assertThat(o.getShippingCostCzk()).isEqualTo(108L);
                assertThat(o.getTotalCzk()).isEqualTo(216L);
                assertThat(o.getSubtotal()).isEqualTo(4.0);
                assertThat(o.getShippingCost()).isEqualTo(4.0);
                assertThat(o.getTotal()).isEqualTo(8.0);
            });
    }

    @Test
    void czk_c_missingPriceCzk_fallback54() {
        savedProductCzk(802, 1, 2.0, null, 0);
        PFLOrderDTO o = orderService.createOrder(czkRequest(802, 1, 1, 2));
        assertThat(o.getItems().get(0).getPriceCzk()).isEqualTo(54L);
        assertThat(o.getTotalCzk()).isEqualTo(54L);
    }

    @Test
    void czk_e_personalPickup_zero() {
        savedProductCzk(804, 1, 2.0, 54L, 0);
        PFLOrderDTO o = orderService.createOrder(czkRequest(804, 1, 1, 2));
        assertThat(o.getShippingCostCzk()).isZero();
        assertThat(o.getShippingCost()).isZero();
    }
}
