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
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import cz.antik.newsletter.model.pofil.dao.PFLCounterDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import cz.antik.newsletter.repository.pofil.PFLProductRepository;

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

    // ─── tests ──────────────────────────────────────────────────────────────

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

        startLatch.countDown(); // release both threads simultaneously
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

        // First cancel: stock restored
        orderService.updateStatus(order.getOrderNumber(), "CANCELLED", null);
        assertThat(productRepository.findByPofilId(2).get().getStock()).isEqualTo(1);
        assertThat(productRepository.findByPofilId(2).get().getAdminStatus()).isEqualTo("FOR_SALE");

        // Second cancel: rejected by state machine
        assertThatThrownBy(() -> orderService.updateStatus(order.getOrderNumber(), "CANCELLED", null))
            .isInstanceOf(IllegalStateException.class);

        // Stock unchanged after rejected cancel
        assertThat(productRepository.findByPofilId(2).get().getStock()).isEqualTo(1);
    }

    /**
     * Two-item order where the second item is unavailable:
     * first item's stock must be restored, no order saved.
     */
    @Test
    void partialFailure_firstItemStockRestored_orderNotSaved() {
        savedProduct(3, 1); // product 3 available
        // product 4 not inserted → unavailable

        assertThatThrownBy(() -> orderService.createOrder(orderRequest(3, 4)))
            .isInstanceOf(PFLOrderValidationException.class)
            .satisfies(e -> assertThat(((PFLOrderValidationException) e).getUnavailablePofilIds())
                .containsExactly(4));

        // Product 3 stock must be fully restored
        assertThat(productRepository.findByPofilId(3).get().getStock()).isEqualTo(1);
        assertThat(productRepository.findByPofilId(3).get().getAdminStatus()).isEqualTo("FOR_SALE");

        // No order persisted
        assertThat(orderRepository.count()).isEqualTo(0);
    }

    /**
     * Invalid status transition (DELIVERED → PENDING) must throw and leave
     * the order in DELIVERED state.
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

        // Order still DELIVERED
        assertThat(orderRepository.findByOrderNumber(order.getOrderNumber()).get().getStatus())
            .isEqualTo("DELIVERED");
    }

    /**
     * Three sequential orders must get consecutive year-prefixed numbers:
     * YYYY00001, YYYY00002, YYYY00003. variableSymbol must equal orderNumber (all digits).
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

        // variableSymbol must be all digits and equal to orderNumber
        assertThat(o1.getVariableSymbol()).matches("\\d+").isEqualTo(o1.getOrderNumber());
        assertThat(o2.getVariableSymbol()).matches("\\d+").isEqualTo(o2.getOrderNumber());
        assertThat(o3.getVariableSymbol()).matches("\\d+").isEqualTo(o3.getOrderNumber());

        // max 10 digits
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
                    // unexpected failures counted as missing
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

        // All numbers are numeric and ≤10 chars
        orderNumbers.forEach(num -> {
            assertThat(num).matches("\\d+");
            assertThat(num).hasSizeLessThanOrEqualTo(10);
        });

        // Sequences form a contiguous range 1..n (no gaps)
        int year = ZonedDateTime.now(ZoneId.of("Europe/Prague")).getYear();
        Set<Long> expectedSeqs = IntStream.rangeClosed(1, n)
            .mapToObj(Long::valueOf)
            .collect(Collectors.toSet());
        Set<Long> actualSeqs = orderNumbers.stream()
            .map(num -> Long.parseLong(num.substring(4))) // strip year prefix
            .collect(Collectors.toSet());
        assertThat(actualSeqs).isEqualTo(expectedSeqs);
    }
}
