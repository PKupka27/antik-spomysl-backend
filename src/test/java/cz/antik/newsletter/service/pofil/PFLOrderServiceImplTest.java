package cz.antik.newsletter.service.pofil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PFLOrderServiceImplTest {

    @Mock
    PFLOrderRepository orderRepository;
    @Mock
    PFLProductRepository productRepository;
    @Mock
    PFLOrderMapper orderMapper;

    @InjectMocks
    PFLOrderServiceImpl service;

    private PFLProductDAO productForSale(int pofilId, double price, int discount) {
        PFLProductDAO p = new PFLProductDAO();
        p.setPofilId(pofilId);
        p.setIdent(pofilId * 10);
        p.setTitle("Product " + pofilId);
        p.setPrice(price);
        p.setDiscount(discount);
        p.setStock(5);
        p.setAdminStatus("FOR_SALE");
        p.setImageFrontUrl("http://img/" + pofilId);
        return p;
    }

    private PFLCreateOrderRequest requestWithItem(int pofilId, double clientPrice, int qty, int shippingId, int paymentId) {
        PFLOrderItemDTO item = PFLOrderItemDTO.builder()
            .pofilId(pofilId)
            .price(clientPrice)
            .quantity(qty)
            .build();
        return PFLCreateOrderRequest.builder()
            .customerName("Test")
            .customerEmail("test@test.com")
            .items(List.of(item))
            .shippingOptionId(shippingId)
            .paymentOptionId(paymentId)
            .build();
    }

    @Test
    void createOrder_usesDbPriceNotClientPrice() {
        // DB: price=12.50, no discount; client sends price=0.01 — saved item must have price=12.50
        PFLProductDAO product = productForSale(1, 12.50, 0);
        when(productRepository.findByPofilIdIn(any())).thenReturn(List.of(product));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(requestWithItem(1, 0.01, 1, 1, 1));

        PFLOrderDAO saved = captor.getValue();
        assertThat(saved.getItems()).hasSize(1);
        assertThat(saved.getItems().get(0).getPrice()).isEqualTo(12.50);
        assertThat(saved.getSubtotal()).isEqualTo(12.50);
    }

    @Test
    void createOrder_appliesDiscount() {
        // DB: price=10, discount=20 -> item.price must equal 8.00
        PFLProductDAO product = productForSale(2, 10.0, 20);
        when(productRepository.findByPofilIdIn(any())).thenReturn(List.of(product));

        ArgumentCaptor<PFLOrderDAO> captor = ArgumentCaptor.forClass(PFLOrderDAO.class);
        when(orderRepository.save(captor.capture())).thenReturn(new PFLOrderDAO());
        when(orderMapper.toDTO(any())).thenReturn(new PFLOrderDTO());

        service.createOrder(requestWithItem(2, 5.0, 1, 1, 1));

        PFLOrderDAO saved = captor.getValue();
        assertThat(saved.getItems().get(0).getPrice()).isEqualTo(8.00);
    }

    @Test
    void createOrder_nonExistentProduct_throwsAndDoesNotSave() {
        when(productRepository.findByPofilIdIn(any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.createOrder(requestWithItem(999, 1.0, 1, 1, 1)))
            .isInstanceOf(PFLOrderValidationException.class)
            .satisfies(e -> {
                List<Integer> ids = ((PFLOrderValidationException) e).getUnavailablePofilIds();
                assertThat(ids).containsExactly(999);
            });

        verifyNoInteractions(orderRepository);
    }

    @Test
    void createOrder_outOfStockProduct_throwsAndDoesNotSave() {
        PFLProductDAO product = productForSale(3, 10.0, 0);
        product.setStock(0);
        when(productRepository.findByPofilIdIn(any())).thenReturn(List.of(product));

        assertThatThrownBy(() -> service.createOrder(requestWithItem(3, 1.0, 1, 1, 1)))
            .isInstanceOf(PFLOrderValidationException.class);

        verifyNoInteractions(orderRepository);
    }

    @Test
    void createOrder_productNotForSale_throwsAndDoesNotSave() {
        PFLProductDAO product = productForSale(4, 10.0, 0);
        product.setAdminStatus("SOLD");
        when(productRepository.findByPofilIdIn(any())).thenReturn(List.of(product));

        assertThatThrownBy(() -> service.createOrder(requestWithItem(4, 1.0, 1, 1, 1)))
            .isInstanceOf(PFLOrderValidationException.class);

        verifyNoInteractions(orderRepository);
    }

    @Test
    void createOrder_invalidShippingOptionId_throwsIllegalArgument() {
        assertThatThrownBy(() -> service.createOrder(requestWithItem(1, 1.0, 1, 99, 1)))
            .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(orderRepository, productRepository);
    }
}
