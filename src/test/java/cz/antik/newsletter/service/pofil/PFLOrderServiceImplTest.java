package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cz.antik.newsletter.configuration.AppPofilProperties;
import cz.antik.newsletter.model.pofil.dao.PFLCounterDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dao.PFLShippingConfigDAO;
import cz.antik.newsletter.model.pofil.dao.PFLShippingCountryEntry;
import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;
import cz.antik.newsletter.model.pofil.dto.PFLPaymentOptionDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;
import cz.antik.newsletter.model.pofil.mappers.PFLOrderMapper;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import cz.antik.newsletter.repository.pofil.PFLShippingConfigRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PFLOrderServiceImplTest {

    @Mock PFLOrderRepository orderRepository;
    @Mock MongoTemplate mongoTemplate;
    @Mock PFLOrderMapper orderMapper;
    @Mock AppPofilProperties appPofilProperties;
    @Mock PFLExchangeRateService exchangeRateService;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock PFLShippingConfigRepository shippingConfigRepository;
    @Mock Clock clock;

    @InjectMocks PFLOrderServiceImpl service;

    @BeforeEach
    void setUpDefaults() {
        lenient().when(exchangeRateService.current())
            .thenReturn(new PFLExchangeRateService.Rates(27.0, 1.30, 27.0, false, false, false));
        // Provide a stable 2026 timestamp so ZonedDateTime.now(clock) returns year 2026
        // → old order-number format YYYYNNNNN is used in all tests that do not override this.
        lenient().when(clock.instant()).thenReturn(Instant.parse("2026-06-01T10:00:00Z"));
        lenient().when(clock.getZone()).thenReturn(ZoneId.of("Europe/Prague"));
        // Order-number format config: new format from 2027
        lenient().when(appPofilProperties.orderNumberNewFormatFromYear()).thenReturn(2027);
    }

    /** Stubs the counter (needed whenever createOrder is called). */
    private void stubCounter() {
        PFLCounterDAO counter = new PFLCounterDAO();
        counter.setId("order-test");
        counter.setSeq(1L);
        doReturn(counter).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLCounterDAO.class));
    }

    /** Stubs counter + exchange rate + VAT config + discounts=false for full order saves. */
    private void stubOrderDefaults() {
        stubCounter();
        when(exchangeRateService.current()).thenReturn(new PFLExchangeRateService.Rates(25.0, 1.30, 25.0, false, false, false));
        when(appPofilProperties.vatPayer()).thenReturn(false);
        when(appPofilProperties.discountsEnabled()).thenReturn(false);
    }

    private PFLProductDAO dbProduct(int pofilId, double price, int discount, int stock) {
        PFLProductDAO p = new PFLProductDAO();
        p.setPofilId(pofilId);
        p.setIdent(pofilId * 10);
        p.setTitle("Product " + pofilId);
        p.setPrice(price);
        p.setDiscount(discount);
        p.setStock(stock);
        p.setAdminStatus(stock > 0 ? "FOR_SALE" : "SOLD");
        p.setImageFrontUrl("http://img/" + pofilId);
        return p;
    }

    private PFLCreateOrderRequest request(int pofilId, double clientPrice, int qty, int shippingId, int paymentId) {
        PFLOrderItemDTO item = PFLOrderItemDTO.builder()
            .pofilId(pofilId).price(clientPrice).quantity(qty).build();
        return PFLCreateOrderRequest.builder()
            .customerName("Test").customerEmail("test@test.com").customerPhone("123")
            .billingStreet("S").billingCity("C").billingZip("Z").billingCountry("CZ")
            .items(new ArrayList<>(List.of(item)))
            .shippingOptionId(shippingId).paymentOptionId(paymentId)
            .termsAccepted(true)
            .build();
    }

    @Test
    void createOrder_usesDbPriceNotClientPrice() {
        stubOrderDefaults();
        PFLProductDAO returned = dbProduct(1, 12.50, 0, 1);
        returned.setPriceCzk(300L); // kurz 25 → 12 €

        doReturn(returned).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        PFLCreateOrderRequest req = request(1, 0.01, 1, 1, 2);
        req.getItems().get(0).setPriceCzk(1L); // klientská Kč cena se také ignoruje
        service.createOrder(req);

        PFLOrderDAO saved = captor.getValue();
        assertThat(saved.getItems().get(0).getPriceCzk()).isEqualTo(300L);
        assertThat(saved.getItems().get(0).getPrice()).isEqualTo(12.0);
        assertThat(saved.getSubtotalCzk()).isEqualTo(300L);
        assertThat(saved.getSubtotal()).isEqualTo(12.0);
    }

    /**
     * discounts-enabled=false (default): price must be the full base price, discount ignored.
     */
    @Test
    void createOrder_discountsDisabled_fullPrice() {
        stubOrderDefaults();
        when(appPofilProperties.discountsEnabled()).thenReturn(false);
        PFLProductDAO returned = dbProduct(2, 10.0, 20, 1); // 20% discount, but disabled

        doReturn(returned).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(request(2, 5.0, 1, 1, 2));

        assertThat(captor.getValue().getItems().get(0).getPrice()).isEqualTo(10.00); // full price
    }

    /**
     * discounts-enabled=true: 20% discount on price=10 → expected item.price=8.00.
     */
    @Test
    void createOrder_discountsEnabled_appliesDiscount() {
        stubOrderDefaults();
        when(appPofilProperties.discountsEnabled()).thenReturn(true);
        PFLProductDAO returned = dbProduct(2, 10.0, 20, 0); // stock hits 0

        doReturn(returned).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(request(2, 5.0, 1, 1, 2));

        assertThat(captor.getValue().getItems().get(0).getPrice()).isEqualTo(8.00);
    }

    @Test
    void createOrder_unavailableProduct_throwsAndDoesNotSave() {
        stubCounter();
        doReturn(null).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        assertThatThrownBy(() -> service.createOrder(request(999, 1.0, 1, 1, 2)))
            .isInstanceOf(PFLOrderValidationException.class)
            .satisfies(e -> assertThat(((PFLOrderValidationException) e).getUnavailablePofilIds())
                .containsExactly(999));

        verifyNoInteractions(orderRepository);
    }

    @Test
    void createOrder_invalidShippingOptionId_throwsIllegalArgument() {
        assertThatThrownBy(() -> service.createOrder(request(1, 1.0, 1, 99, 1)))
            .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(orderRepository, mongoTemplate);
    }

    // ─── updateStatus ─────────────────────────────────────────────────────────

    @Test
    void updateStatus_nullStatus_throwsIllegalArgument() {
        assertThatThrownBy(() -> service.updateStatus("ANY", null, null))
            .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(orderRepository, mongoTemplate);
    }

    @Test
    void updateStatus_unknownStatus_throwsIllegalArgument() {
        assertThatThrownBy(() -> service.updateStatus("ANY", "GARBAGE", null))
            .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(orderRepository, mongoTemplate);
    }

    @Test
    void updateStatus_orderNotFound_throwsPFLNotFoundException() {
        when(orderRepository.findByOrderNumber("MISSING")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.updateStatus("MISSING", "CONFIRMED", null))
            .isInstanceOf(PFLNotFoundException.class);
    }

    @Test
    void updateStatus_invalidTransition_throwsIllegalStateException() {
        PFLOrderDAO order = new PFLOrderDAO();
        order.setOrderNumber("PFL-TEST");
        order.setStatus("DELIVERED");
        order.setStatusHistory(new ArrayList<>());
        when(orderRepository.findByOrderNumber("PFL-TEST")).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.updateStatus("PFL-TEST", "PENDING", null))
            .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void updateStatus_cancelled_callsRestoreStock() {
        PFLOrderItemDAO item = PFLOrderItemDAO.builder().pofilId(1).quantity(1).build();
        PFLOrderDAO order = new PFLOrderDAO();
        order.setOrderNumber("PFL-TEST");
        order.setStatus("PENDING");
        order.setItems(List.of(item));
        order.setStatusHistory(new ArrayList<>());
        when(orderRepository.findByOrderNumber("PFL-TEST")).thenReturn(Optional.of(order));

        PFLOrderDAO updated = new PFLOrderDAO();
        updated.setStatus("CANCELLED");
        updated.setStatusHistory(new ArrayList<>());
        updated.setItems(List.of(item));
        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class),
            any(FindAndModifyOptions.class), eq(PFLOrderDAO.class))).thenReturn(updated);
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.updateStatus("PFL-TEST", "CANCELLED", "customer request");

        verify(mongoTemplate).updateFirst(any(Query.class), any(Update.class), eq(PFLProductDAO.class));
    }

    // ─── completeOrder ────────────────────────────────────────────────────────

    @Test
    void completeOrder_fromCancelled_throwsIllegalStateException() {
        PFLOrderDAO order = new PFLOrderDAO();
        order.setOrderNumber("PFL-DONE");
        order.setStatus("CANCELLED");
        order.setStatusHistory(new ArrayList<>());
        when(orderRepository.findByOrderNumber("PFL-DONE")).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.completeOrder("PFL-DONE"))
            .isInstanceOf(IllegalStateException.class);
    }

    // ─── VAT ─────────────────────────────────────────────────────────────────

    @Test
    void createOrder_vatPayerFalse_noVat() {
        stubOrderDefaults();
        PFLProductDAO product = dbProduct(10, 10.0, 0, 1);

        doReturn(product).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(request(10, 0, 1, 1, 2));

        PFLOrderDAO saved = captor.getValue();
        assertThat(saved.getCurrency()).isEqualTo("CZK");
        assertThat(saved.getVatAmountCzk()).isNull();
        assertThat(saved.getVatRate()).isEqualTo(0.0);
        assertThat(saved.getVatAmount()).isEqualTo(0.0);
        assertThat(saved.getPriceIncludesVat()).isFalse();
        assertThat(saved.getExchangeRateEurCzk()).isEqualTo(25.0);
        assertThat(saved.getTotalCzk()).isEqualTo(250L);
    }

    @Test
    void createOrder_vatPayerTrue_21pct_computesVatAmount() {
        stubOrderDefaults();
        when(appPofilProperties.vatPayer()).thenReturn(true);
        when(appPofilProperties.vatRate()).thenReturn(0.21);

        PFLProductDAO product = dbProduct(11, 4.84, 0, 1);
        product.setPriceCzk(121L);

        doReturn(product).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(request(11, 0, 1, 1, 2));

        PFLOrderDAO saved = captor.getValue();
        assertThat(saved.getPriceIncludesVat()).isTrue();
        assertThat(saved.getVatRate()).isEqualTo(0.21);
        assertThat(saved.getVatAmountCzk()).isEqualTo(21L);   // round(121 × 0.21 / 1.21)
        assertThat(saved.getVatAmount()).isEqualTo(0.84);     // 21 / 25 = 0,84 €
        assertThat(saved.getTotalCzk()).isEqualTo(121L);
    }

    // ─── vatIncluded snapshot ─────────────────────────────────────────────────

    @Test
    void createOrder_vatIncludedTrue_snapshotsTrue() {
        stubOrderDefaults();
        PFLProductDAO product = dbProduct(20, 10.0, 0, 1);
        product.setVatIncluded(true);

        doReturn(product).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(request(20, 10.0, 1, 1, 2));

        assertThat(captor.getValue().getItems().get(0).getVatIncluded()).isTrue();
    }

    @Test
    void createOrder_vatIncludedNull_snapshotsFalse() {
        stubOrderDefaults();
        PFLProductDAO product = dbProduct(21, 10.0, 0, 1);
        product.setVatIncluded(null);

        doReturn(product).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(request(21, 10.0, 1, 1, 2));

        assertThat(captor.getValue().getItems().get(0).getVatIncluded()).isFalse();
    }

    // ─── item price (PFLPricing.discountedCzk, dříve calculateItemPrice) ─────

    @Test
    void discountedCzk_discountsDisabled_returnsFullPrice() {
        assertThat(PFLPricing.discountedCzk(250L, 20, false)).isEqualTo(250L);
    }

    @Test
    void discountedCzk_discountsEnabled_appliesDiscount() {
        assertThat(PFLPricing.discountedCzk(250L, 20, true)).isEqualTo(200L);
    }

    @Test
    void discountedCzk_discountsEnabled_noDiscount_returnsFullPrice() {
        assertThat(PFLPricing.discountedCzk(250L, 0, true)).isEqualTo(250L);
        assertThat(PFLPricing.discountedCzk(250L, null, true)).isEqualTo(250L);
    }

    // ─── multiple quantity (Part A) ───────────────────────────────────────────

    /**
     * qty=3 on a product with stock=5: order saved, item.quantity=3, subtotal=price×3.
     */
    @Test
    void createOrder_qty3_stock5_accepted() {
        stubOrderDefaults();
        PFLProductDAO returned = dbProduct(30, 10.0, 0, 2); // stock after decrement (5-3=2)
        returned.setAdminStatus("FOR_SALE");

        doReturn(returned).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(request(30, 10.0, 3, 1, 2));

        PFLOrderDAO saved = captor.getValue();
        assertThat(saved.getItems().get(0).getQuantity()).isEqualTo(3);
        assertThat(saved.getSubtotal()).isEqualTo(30.00);
    }

    /**
     * qty exceeds stock: 409 thrown with availableStock map.
     */
    @Test
    void createOrder_qtyExceedsStock_throwsWith_availableStock() {
        stubCounter();
        // findAndModify returns null (not enough stock)
        doReturn(null).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));
        // findOne (fetch current stock) returns product with stock=5
        PFLProductDAO current = dbProduct(31, 10.0, 0, 5);
        doReturn(current).when(mongoTemplate)
            .findOne(any(Query.class), eq(PFLProductDAO.class));

        assertThatThrownBy(() -> service.createOrder(request(31, 10.0, 6, 1, 2)))
            .isInstanceOf(PFLOrderValidationException.class)
            .satisfies(e -> {
                PFLOrderValidationException ex = (PFLOrderValidationException) e;
                assertThat(ex.getUnavailablePofilIds()).containsExactly(31);
                assertThat(ex.getAvailableStock()).containsEntry(31, 5);
            });

        verifyNoInteractions(orderRepository);
    }

    /**
     * availableStock in exception response: existing test still passes (unavailablePofilIds present).
     */
    @Test
    void createOrder_unavailableProduct_availableStockZeroWhenNotFound() {
        stubCounter();
        doReturn(null).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));
        // findOne returns null (product doesn't exist at all)
        doReturn(null).when(mongoTemplate)
            .findOne(any(Query.class), eq(PFLProductDAO.class));

        assertThatThrownBy(() -> service.createOrder(request(999, 1.0, 1, 1, 2)))
            .isInstanceOf(PFLOrderValidationException.class)
            .satisfies(e -> {
                PFLOrderValidationException ex = (PFLOrderValidationException) e;
                assertThat(ex.getUnavailablePofilIds()).containsExactly(999);
                assertThat(ex.getAvailableStock()).containsEntry(999, 0);
            });
    }

    // ─── platba hotově (pay=2) ────────────────────────────────────────────────

    /**
     * pay=2 (Hotově při osobním odběru) + ship=1 (Osobní odběr) → objednávka vznikne,
     * paymentName = "Hotově při osobním odběru".
     */
    @Test
    void createOrder_pay2_ship1_succeeds_paymentNameIsCash() {
        stubOrderDefaults();
        PFLProductDAO product = dbProduct(50, 10.0, 0, 1);

        doReturn(product).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(request(50, 10.0, 1, 1, 2));

        PFLOrderDAO saved = captor.getValue();
        assertThat(saved.getPaymentOptionId()).isEqualTo(2);
        assertThat(saved.getPaymentName()).isEqualTo("Hotově při osobním odběru");
        assertThat(saved.getShippingOptionId()).isEqualTo(1);
    }

    /**
     * pay=2, ship=2 → PFLPaymentNotAvailableException; counter not consumed, no order saved.
     */
    @Test
    void createOrder_pay2_ship2_throwsPaymentNotAvailable_noCounter() {
        // No counter stub — counter must NOT be called
        assertThatThrownBy(() -> service.createOrder(request(51, 10.0, 1, 2, 2)))
            .isInstanceOf(PFLPaymentNotAvailableException.class);

        verifyNoInteractions(orderRepository);
        // mongoTemplate must NOT be called at all (no counter, no reservation)
        verifyNoInteractions(mongoTemplate);
    }

    /**
     * pay=2, ship=3 → PFLPaymentNotAvailableException; no counter, no stock change.
     */
    @Test
    void createOrder_pay2_ship3_throwsPaymentNotAvailable() {
        assertThatThrownBy(() -> service.createOrder(request(52, 10.0, 1, 3, 2)))
            .isInstanceOf(PFLPaymentNotAvailableException.class);

        verifyNoInteractions(orderRepository);
        verifyNoInteractions(mongoTemplate);
    }

    // ─── isPaymentAllowed ─────────────────────────────────────────────────────

    @Test
    void isPaymentAllowed_pay1_anyShipping_isAllowed() {
        // Bank transfer only for postal methods; personal pickup is cash only
        assertThat(PFLOrderServiceImpl.isPaymentAllowed(1, 1)).isFalse();
        assertThat(PFLOrderServiceImpl.isPaymentAllowed(1, 2)).isTrue();
        assertThat(PFLOrderServiceImpl.isPaymentAllowed(1, 3)).isTrue();
        assertThat(PFLOrderServiceImpl.isPaymentAllowed(1, 5)).isTrue();
    }

    @Test
    void isPaymentAllowed_pay1_ship4_notAllowedYet() {
        // 4 = Balíkovna, reserved — not in POSTAL yet
        assertThat(PFLOrderServiceImpl.isPaymentAllowed(1, 4)).isFalse();
    }

    @Test
    void isPaymentAllowed_pay2_ship1_isAllowed() {
        assertThat(PFLOrderServiceImpl.isPaymentAllowed(2, 1)).isTrue();
    }

    @Test
    void isPaymentAllowed_pay2_ship2_notAllowed() {
        assertThat(PFLOrderServiceImpl.isPaymentAllowed(2, 2)).isFalse();
    }

    @Test
    void isPaymentAllowed_pay2_ship3_notAllowed() {
        assertThat(PFLOrderServiceImpl.isPaymentAllowed(2, 3)).isFalse();
    }

    @Test
    void isPaymentAllowed_pay2_ship5_notAllowed() {
        assertThat(PFLOrderServiceImpl.isPaymentAllowed(2, 5)).isFalse();
    }

    @Test
    void isPaymentAllowed_unknownPayment_notAllowed() {
        assertThat(PFLOrderServiceImpl.isPaymentAllowed(99, 1)).isFalse();
    }

    // ─── payment / shipping combos in createOrder ─────────────────────────────

    @Test
    void createOrder_pay1_ship1_throwsPaymentNotAvailable_noCounter() {
        assertThatThrownBy(() -> service.createOrder(request(53, 10.0, 1, 1, 1)))
            .isInstanceOf(PFLPaymentNotAvailableException.class)
            .hasMessage("Osobní odběr lze zaplatit pouze hotově při převzetí.");

        verifyNoInteractions(orderRepository, mongoTemplate, shippingConfigRepository);
    }

    @Test
    void createOrder_pay2_ship5_messageSaysCashOnlyOnPickup() {
        assertThatThrownBy(() -> service.createOrder(request(54, 10.0, 1, 5, 2)))
            .isInstanceOf(PFLPaymentNotAvailableException.class)
            .hasMessage("Platba hotově je možná jen při osobním odběru.");

        verifyNoInteractions(orderRepository, mongoTemplate);
    }

    @Test
    void createOrder_ship5_usesRateFromConfig_andSnapshotsName() {
        stubOrderDefaults();
        stubShippingConfig(country("CZ", Map.of("2", 2.0, "3", 4.0, "5", 5.5)));
        doReturn(dbProduct(60, 10.0, 0, 1)).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));
        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(request(60, 10.0, 1, 5, 1));

        PFLOrderDAO saved = captor.getValue();
        assertThat(saved.getShippingOptionId()).isEqualTo(5);
        assertThat(saved.getShippingName()).isEqualTo("Doporučené psaní");
        assertThat(saved.getShippingCostCzk()).isEqualTo(138L); // fallback round(5.5 × 25)
        assertThat(saved.getShippingCost()).isEqualTo(5.52);    // 138 / 25 = 5,52
        assertThat(saved.getSubtotal()).isEqualTo(10.0);
        assertThat(saved.getTotal()).isEqualTo(15.52);
        assertThat(saved.getTotalCzk()).isEqualTo(388L);
        assertThat(saved.getPaymentOptionId()).isEqualTo(1);
    }

    @Test
    void createOrder_ship5_countryWithoutRate_throwsShippingNotAvailable() {
        stubShippingConfig(country("CZ", Map.of("2", 2.0, "3", 4.0)));

        assertThatThrownBy(() -> service.createOrder(request(61, 10.0, 1, 5, 1)))
            .isInstanceOf(PFLShippingNotAvailableException.class);

        verifyNoInteractions(orderRepository, mongoTemplate);
    }

    @Test
    void createOrder_ship3_foreignCountry_throwsShippingNotAvailable_evenWithRate() {
        PFLCreateOrderRequest req = request(62, 10.0, 1, 3, 1);
        req.setBillingCountry("DE");

        assertThatThrownBy(() -> service.createOrder(req))
            .isInstanceOf(PFLShippingNotAvailableException.class)
            .hasMessage("Cenné psaní posíláme jen v rámci České republiky.");

        // rejected before config load, counter, stock reservation and save
        verifyNoInteractions(orderRepository, mongoTemplate, shippingConfigRepository);
    }

    @Test
    void createOrder_ship5_foreignCountry_usesForeignRate() {
        stubOrderDefaults();
        stubShippingConfig(country("DE", Map.of("2", 10.0, "3", 20.0, "5", 12.0)));
        doReturn(dbProduct(63, 10.0, 0, 1)).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));
        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());
        PFLCreateOrderRequest req = request(63, 10.0, 1, 5, 1);
        req.setBillingCountry("DE");

        service.createOrder(req);

        assertThat(captor.getValue().getShippingCost()).isEqualTo(12.0);
        assertThat(captor.getValue().getShippingCountry()).isEqualTo("DE");
    }

    // ─── getShippingOptions ───────────────────────────────────────────────────

    @Test
    void getShippingOptions_includes5_onlyWhenRateExists() {
        stubShippingConfig(country("CZ", Map.of("2", 2.0, "3", 4.0)));
        assertThat(service.getShippingOptions("CZ")).extracting(PFLShippingOptionDTO::getId)
            .containsExactly(1, 2, 3);

        stubShippingConfig(country("CZ", Map.of("2", 2.0, "3", 4.0, "5", 5.5)));
        List<PFLShippingOptionDTO> opts = service.getShippingOptions("CZ");
        assertThat(opts).extracting(PFLShippingOptionDTO::getId).containsExactly(1, 2, 3, 5);
        assertThat(opts.get(3).getName()).isEqualTo("Doporučené psaní");
        // kurz nestubnutý (0) → výchozí 27: round(5.5 × 27) = 149 Kč → 149/27 = 5,518… → 5,52 €
        assertThat(opts.get(3).getCostCzk()).isEqualTo(149L);
        assertThat(opts.get(3).getCost()).isEqualTo(5.52);
    }

    @Test
    void getShippingOptions_DE_withRate3_doesNotReturn3() {
        stubShippingConfig(country("DE", Map.of("2", 10.0, "3", 20.0, "5", 12.0)));
        assertThat(service.getShippingOptions("DE")).extracting(PFLShippingOptionDTO::getId)
            .containsExactly(1, 2, 5);
    }

    @Test
    void getShippingOptions_CZ_returns3() {
        stubShippingConfig(country("CZ", Map.of("3", 4.0)));
        List<PFLShippingOptionDTO> opts = service.getShippingOptions("CZ");
        assertThat(opts).extracting(PFLShippingOptionDTO::getId).containsExactly(1, 3);
        assertThat(opts.get(1).getName()).isEqualTo("Cenné psaní");
    }

    // ─── getPaymentOptions ────────────────────────────────────────────────────

    @Test
    void getPaymentOptions_noShipping_returnsBoth() {
        List<PFLPaymentOptionDTO> opts = service.getPaymentOptions();
        assertThat(opts).hasSize(2);
        assertThat(opts).extracting(PFLPaymentOptionDTO::getId).containsExactly(1, 2);
        assertThat(opts.get(0).getShippingOptionIds()).containsExactly(2, 3, 5);
        assertThat(opts.get(1).getShippingOptionIds()).containsExactly(1);
    }

    @Test
    void getPaymentOptions_ship1_returnsOnlyCash() {
        assertThat(service.getPaymentOptions(1)).extracting(PFLPaymentOptionDTO::getId).containsExactly(2);
    }

    @Test
    void getPaymentOptions_shippingId2_returnsOnlyBankTransfer() {
        assertThat(service.getPaymentOptions(2)).extracting(PFLPaymentOptionDTO::getId).containsExactly(1);
    }

    @Test
    void getPaymentOptions_shippingId3_returnsOnlyBankTransfer() {
        assertThat(service.getPaymentOptions(3)).extracting(PFLPaymentOptionDTO::getId).containsExactly(1);
    }

    @Test
    void getPaymentOptions_ship5_returnsOnlyTransfer() {
        assertThat(service.getPaymentOptions(5)).extracting(PFLPaymentOptionDTO::getId).containsExactly(1);
    }

    // ─── helpers ──────────────────────────────────────────────────────────────

    private static PFLShippingCountryEntry country(String code, Map<String, Double> rates) {
        return PFLShippingCountryEntry.builder()
            .code(code).name(code).enabled(true).sortOrder(1).rates(new HashMap<>(rates)).build();
    }

    private void stubShippingConfig(PFLShippingCountryEntry... countries) {
        when(shippingConfigRepository.findById("default")).thenReturn(Optional.of(
            PFLShippingConfigDAO.builder().id("default").countries(List.of(countries)).build()));
    }

    // ─── year boundary 2026 → 2027 ───────────────────────────────────────────

    /**
     * On 2026-12-31T23:59:59 CET the old format is used (counter "order-2026", starts with "2026").
     * On 2027-01-01T00:00:00 CET the new format kicks in (counter "order-2027", = "102700001").
     * variableSymbol must equal orderNumber in both cases.
     */
    @Test
    void createOrder_yearBoundary_2026and2027() {
        // 2026-12-31T23:59:59 CET = 2026-12-31T22:59:59Z
        // 2027-01-01T00:00:00 CET = 2026-12-31T23:00:00Z
        Instant instant2026 = Instant.parse("2026-12-31T22:59:59Z");
        Instant instant2027 = Instant.parse("2026-12-31T23:00:00Z");

        stubOrderDefaults();
        PFLProductDAO product = dbProduct(80, 10.0, 0, 1);
        doReturn(product).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class),
                    any(FindAndModifyOptions.class), eq(PFLProductDAO.class));
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        ArgumentCaptor<PFLOrderDAO> orderCaptor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(orderCaptor.capture())).thenReturn(new PFLOrderDAO());

        // ── 2026 ──────────────────────────────────────────────────────────────────
        when(clock.instant()).thenReturn(instant2026);
        service.createOrder(request(80, 10.0, 1, 1, 2));

        // ── 2027 ──────────────────────────────────────────────────────────────────
        when(clock.instant()).thenReturn(instant2027);
        service.createOrder(request(80, 10.0, 1, 1, 2));

        List<PFLOrderDAO> allSaved = orderCaptor.getAllValues();
        assertThat(allSaved).hasSize(2);

        PFLOrderDAO dao2026 = allSaved.get(0);
        assertThat(dao2026.getOrderNumber()).startsWith("2026");
        assertThat(dao2026.getVariableSymbol()).isEqualTo(dao2026.getOrderNumber());

        PFLOrderDAO dao2027 = allSaved.get(1);
        assertThat(dao2027.getOrderNumber()).isEqualTo("102700001");
        assertThat(dao2027.getVariableSymbol()).isEqualTo("102700001");

        // Verify counter keys: "order-2026" then "order-2027"
        ArgumentCaptor<Query> counterCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate, times(2)).findAndModify(
            counterCaptor.capture(), any(AggregationUpdate.class),
            any(FindAndModifyOptions.class), eq(PFLCounterDAO.class));
        assertThat(counterCaptor.getAllValues().get(0).getQueryObject().getString("_id"))
            .isEqualTo("order-2026");
        assertThat(counterCaptor.getAllValues().get(1).getQueryObject().getString("_id"))
            .isEqualTo("order-2027");
    }

    // ─── objednávka v Kč (kurz 27) ───────────────────────────────────────────

    private ArgumentCaptor<PFLOrderDAO> stubCzkOrder(PFLProductDAO product, boolean discounts) {
        return stubCzkOrder(product, discounts, 27.0, 27.0);
    }

    private ArgumentCaptor<PFLOrderDAO> stubCzkOrder(PFLProductDAO product, boolean discounts,
                                                     double customerRate, double internalRate) {
        stubCounter();
        when(exchangeRateService.current()).thenReturn(
            new PFLExchangeRateService.Rates(internalRate, 1.30, customerRate, false, false, false));
        when(appPofilProperties.vatPayer()).thenReturn(false);
        when(appPofilProperties.discountsEnabled()).thenReturn(discounts);
        doReturn(product).when(mongoTemplate)
            .findAndModify(any(Query.class), any(AggregationUpdate.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));
        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());
        return captor;
    }

    private static PFLShippingCountryEntry countryCzk(String code, Map<String, Long> ratesCzk) {
        return PFLShippingCountryEntry.builder()
            .code(code).name(code).enabled(true).sortOrder(1).ratesCzk(new HashMap<>(ratesCzk)).build();
    }

    @Test
    void czk_a_priceCzk55_ratesCzk110_allAmountsInCzkAndEurCents() {
        PFLProductDAO p = dbProduct(100, 2.04, 0, 1);
        p.setPriceCzk(55L);
        ArgumentCaptor<PFLOrderDAO> captor = stubCzkOrder(p, false);
        stubShippingConfig(countryCzk("CZ", Map.of("2", 110L)));

        service.createOrder(request(100, 0.01, 1, 2, 1));

        PFLOrderDAO o = captor.getValue();
        assertThat(o.getItems().get(0).getPriceCzk()).isEqualTo(55L);
        assertThat(o.getItems().get(0).getPrice()).isEqualTo(2.04);
        assertThat(o.getSubtotalCzk()).isEqualTo(55L);
        assertThat(o.getSubtotal()).isEqualTo(2.04);
        assertThat(o.getShippingCostCzk()).isEqualTo(110L);
        assertThat(o.getShippingCost()).isEqualTo(4.08);
        assertThat(o.getTotalCzk()).isEqualTo(165L);
        assertThat(o.getTotal()).isEqualTo(6.12);
        assertThat(Double.toString(o.getTotal())).isEqualTo("6.12"); // žádné 6.1199999
        assertThat(o.getCurrency()).isEqualTo("CZK");
        assertThat(o.getExchangeRateEurCzk()).isEqualTo(27.0);
    }

    @Test
    void czk_customerRate24_eurFromCustomerRate_orderStoresCustomerRate() {
        PFLProductDAO p = dbProduct(110, 2.04, 0, 1);
        p.setPriceCzk(55L);
        ArgumentCaptor<PFLOrderDAO> captor = stubCzkOrder(p, false, 24.0, 27.0);
        stubShippingConfig(countryCzk("CZ", Map.of("2", 110L)));

        service.createOrder(request(110, 0.01, 1, 2, 1));

        PFLOrderDAO o = captor.getValue();
        assertThat(o.getItems().get(0).getPriceCzk()).isEqualTo(55L);
        assertThat(o.getItems().get(0).getPrice()).isEqualTo(2.30);   // 55/24 = 2,2916… → 2,30
        assertThat(o.getShippingCostCzk()).isEqualTo(110L);
        assertThat(o.getShippingCost()).isEqualTo(4.59);              // 110/24 = 4,5833… → 4,59
        assertThat(o.getSubtotal()).isEqualTo(2.30);
        assertThat(o.getTotal()).isEqualTo(6.89);
        assertThat(o.getTotalCzk()).isEqualTo(165L);
        assertThat(o.getExchangeRateEurCzk()).isEqualTo(24.0);
    }

    @Test
    void czk_customerRate24_missingPriceCzk_fallbackUsesInternal27() {
        PFLProductDAO p = dbProduct(111, 2.0, 0, 1); // bez priceCzk → round(2 × 27 interní) = 54 Kč
        ArgumentCaptor<PFLOrderDAO> captor = stubCzkOrder(p, false, 24.0, 27.0);
        stubShippingConfig(country("CZ", Map.of("2", 4.0))); // doprava jen v EUR → round(4 × 27) = 108 Kč

        service.createOrder(request(111, 0.01, 1, 2, 1));

        PFLOrderDAO o = captor.getValue();
        assertThat(o.getItems().get(0).getPriceCzk()).isEqualTo(54L);
        assertThat(o.getItems().get(0).getPrice()).isEqualTo(2.25);   // 54/24
        assertThat(o.getShippingCostCzk()).isEqualTo(108L);
        assertThat(o.getShippingCost()).isEqualTo(4.50);              // 108/24
        assertThat(o.getExchangeRateEurCzk()).isEqualTo(24.0);
    }

    @Test
    void czk_b_twoTimes54_legacyEurShippingFallback() {
        PFLProductDAO p = dbProduct(101, 2.0, 0, 3);
        p.setPriceCzk(54L);
        ArgumentCaptor<PFLOrderDAO> captor = stubCzkOrder(p, false);
        stubShippingConfig(country("CZ", Map.of("2", 4.0)));

        service.createOrder(request(101, 0.01, 2, 2, 1));

        PFLOrderDAO o = captor.getValue();
        assertThat(o.getSubtotalCzk()).isEqualTo(108L);
        assertThat(o.getShippingCostCzk()).isEqualTo(108L);
        assertThat(o.getTotalCzk()).isEqualTo(216L);
        assertThat(o.getSubtotal()).isEqualTo(4.0);
        assertThat(o.getShippingCost()).isEqualTo(4.0);
        assertThat(o.getTotal()).isEqualTo(8.0);
    }

    @Test
    void czk_c_missingPriceCzk_fallbackFromEur() {
        PFLProductDAO p = dbProduct(102, 2.0, 0, 1); // bez priceCzk → round(2 × 27) = 54 (+ WARN)
        ArgumentCaptor<PFLOrderDAO> captor = stubCzkOrder(p, false);

        service.createOrder(request(102, 0.01, 1, 1, 2));

        assertThat(captor.getValue().getItems().get(0).getPriceCzk()).isEqualTo(54L);
        assertThat(captor.getValue().getItems().get(0).getPrice()).isEqualTo(2.0);
        assertThat(captor.getValue().getTotalCzk()).isEqualTo(54L);
    }

    @Test
    void czk_d_discount50_of55_is28() {
        PFLProductDAO p = dbProduct(103, 2.04, 50, 1);
        p.setPriceCzk(55L);
        ArgumentCaptor<PFLOrderDAO> captor = stubCzkOrder(p, true);

        service.createOrder(request(103, 0.01, 1, 1, 2));

        assertThat(captor.getValue().getItems().get(0).getPriceCzk()).isEqualTo(28L);
        assertThat(captor.getValue().getItems().get(0).getPrice()).isEqualTo(1.04); // 28/27 = 1,037… → 1,04
    }

    @Test
    void czk_e_personalPickup_zeroShipping() {
        PFLProductDAO p = dbProduct(104, 2.0, 0, 1);
        p.setPriceCzk(54L);
        ArgumentCaptor<PFLOrderDAO> captor = stubCzkOrder(p, false);

        service.createOrder(request(104, 0.01, 1, 1, 2));

        assertThat(captor.getValue().getShippingCostCzk()).isZero();
        assertThat(captor.getValue().getShippingCost()).isZero();
        assertThat(captor.getValue().getTotalCzk()).isEqualTo(54L);
        assertThat(captor.getValue().getTotal()).isEqualTo(2.0);
    }
}
