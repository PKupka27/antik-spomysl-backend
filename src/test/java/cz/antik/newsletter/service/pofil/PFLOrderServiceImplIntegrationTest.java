package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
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
import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import cz.antik.newsletter.repository.pofil.PFLProductRepository;
import cz.antik.newsletter.repository.pofil.PFLShippingConfigRepository;
import cz.antik.newsletter.runner.pofil.PFLShippingConfigRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for PFLOrderServiceImpl using real MongoDB via Testcontainers.
 * Requires Docker to be running. Run with: mvn test -Dgroups=integration
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
@Tag("integration")
class PFLOrderServiceImplIntegrationTest {

    @Container
    @ServiceConnection
    static MongoDBContainer mongoDBContainer = new MongoDBContainer("mongo:7");

    @Autowired PFLOrderService orderService;
    @Autowired PFLProductRepository productRepository;
    @Autowired PFLOrderRepository orderRepository;
    @Autowired MongoTemplate mongoTemplate;
    @Autowired PFLShippingConfigRepository shippingConfigRepository;
    @Autowired PFLShippingConfigRunner shippingConfigRunner;

    @BeforeEach
    void setUp() {
        mongoTemplate.dropCollection(PFLProductDAO.class);
        mongoTemplate.dropCollection(PFLOrderDAO.class);
        mongoTemplate.dropCollection(PFLCounterDAO.class);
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
            .paymentOptionId(1)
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
            .paymentOptionId(1)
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

        int year = ZonedDateTime.now(ZoneId.of("Europe/Prague")).getYear();
        String prefix = String.valueOf(year);

        PFLOrderDTO o1 = orderService.createOrder(orderRequest(10));
        PFLOrderDTO o2 = orderService.createOrder(orderRequest(11));
        PFLOrderDTO o3 = orderService.createOrder(orderRequest(12));

        assertThat(o1.getOrderNumber()).isEqualTo(prefix + "00001");
        assertThat(o2.getOrderNumber()).isEqualTo(prefix + "00002");
        assertThat(o3.getOrderNumber()).isEqualTo(prefix + "00003");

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

        int year = ZonedDateTime.now(ZoneId.of("Europe/Prague")).getYear();
        Set<Long> expectedSeqs = IntStream.rangeClosed(1, n)
            .mapToObj(Long::valueOf)
            .collect(Collectors.toSet());
        Set<Long> actualSeqs = orderNumbers.stream()
            .map(num -> Long.parseLong(num.substring(4)))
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
            .paymentOptionId(1)
            .termsAccepted(true)
            .build();

        PFLOrderDTO order = orderService.createOrder(req);
        assertThat(order.getShippingCost()).isEqualTo(0.0);
        assertThat(productRepository.findByPofilId(401).get().getStock()).isEqualTo(0);
    }

    /**
     * getShippingOptions("DE") returns rates from the seeded config (DE: method2=2.2, method3=4.4).
     */
    @Test
    void getShippingOptions_DE_returnsConfiguredRates() {
        List<PFLShippingOptionDTO> options = orderService.getShippingOptions("DE");
        assertThat(options).hasSize(3); // pickup + method 2 + method 3
        PFLShippingOptionDTO method2 = options.stream()
            .filter(o -> o.getId() == 2).findFirst().orElseThrow();
        assertThat(method2.getCost()).isEqualTo(2.2);
        PFLShippingOptionDTO method3 = options.stream()
            .filter(o -> o.getId() == 3).findFirst().orElseThrow();
        assertThat(method3.getCost()).isEqualTo(4.4);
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
}
