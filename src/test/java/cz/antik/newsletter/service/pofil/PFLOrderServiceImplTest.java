package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.configuration.AppPofilProperties;
import cz.antik.newsletter.model.pofil.dao.PFLCounterDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;
import cz.antik.newsletter.model.pofil.mappers.PFLOrderMapper;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import cz.antik.newsletter.repository.pofil.PFLProductRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PFLOrderServiceImplTest {

    @Mock PFLOrderRepository orderRepository;
    @Mock PFLProductRepository productRepository;
    @Mock MongoTemplate mongoTemplate;
    @Mock PFLOrderMapper orderMapper;
    @Mock AppPofilProperties appPofilProperties;

    @InjectMocks PFLOrderServiceImpl service;

    private void stubCounter() {
        PFLCounterDAO counter = new PFLCounterDAO();
        counter.setId("order-test");
        counter.setSeq(1L);
        doReturn(counter).when(mongoTemplate)
            .findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(PFLCounterDAO.class));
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
        stubCounter();
        // DB: price=12.50, no discount; findAndModify returns stock=1 (after dec: was 2→1)
        PFLProductDAO returned = dbProduct(1, 12.50, 0, 1);

        doReturn(returned).when(mongoTemplate)
            .findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(request(1, 0.01, 1, 1, 1));

        PFLOrderDAO saved = captor.getValue();
        assertThat(saved.getItems().get(0).getPrice()).isEqualTo(12.50);
        assertThat(saved.getSubtotal()).isEqualTo(12.50);
    }

    @Test
    void createOrder_appliesDiscount() {
        stubCounter();
        // DB: price=10, discount=20 → expected item.price=8.00
        PFLProductDAO returned = dbProduct(2, 10.0, 20, 0); // stock hits 0

        doReturn(returned).when(mongoTemplate)
            .findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(request(2, 5.0, 1, 1, 1));

        assertThat(captor.getValue().getItems().get(0).getPrice()).isEqualTo(8.00);
    }

    @Test
    void createOrder_unavailableProduct_throwsAndDoesNotSave() {
        stubCounter();
        // findAndModify returns null → product not available (covers: not found, out of stock, not FOR_SALE)
        doReturn(null).when(mongoTemplate)
            .findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(PFLProductDAO.class));

        assertThatThrownBy(() -> service.createOrder(request(999, 1.0, 1, 1, 1)))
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
        when(orderRepository.save(any())).thenReturn(order);
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.updateStatus("PFL-TEST", "CANCELLED", "customer request");

        verify(mongoTemplate).updateFirst(any(Query.class), any(Update.class), eq(PFLProductDAO.class));
    }
}
