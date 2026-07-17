package cz.antik.newsletter.service.pofil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;
import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLPaymentOptionDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;
import cz.antik.newsletter.model.pofil.mappers.PFLOrderMapper;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import lombok.RequiredArgsConstructor;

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

    private final PFLOrderRepository orderRepository;
    private final PFLOrderMapper orderMapper;

    @Override
    public PFLOrderDTO createOrder(PFLCreateOrderRequest request) {
        PFLShippingOptionDTO shipping = SHIPPING_OPTIONS.stream()
            .filter(s -> s.getId().equals(request.getShippingOptionId()))
            .findFirst()
            .orElse(SHIPPING_OPTIONS.get(0));

        PFLPaymentOptionDTO payment = PAYMENT_OPTIONS.stream()
            .filter(p -> p.getId().equals(request.getPaymentOptionId()))
            .findFirst()
            .orElse(PAYMENT_OPTIONS.get(0));

        double subtotal = request.getItems().stream()
            .mapToDouble(i -> i.getPrice() * i.getQuantity())
            .sum();
        double total = subtotal + shipping.getCost();

        long now = Instant.now().getEpochSecond();
        String orderNumber = "PFL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        List<PFLOrderItemDAO> items = request.getItems().stream()
            .map(orderMapper::toItemDAO)
            .collect(Collectors.toList());

        PFLOrderDAO dao = PFLOrderDAO.builder()
            .orderNumber(orderNumber)
            .status("PENDING")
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
            .subtotal(subtotal)
            .total(total)
            .note(request.getNote())
            .createdAt(now)
            .updatedAt(now)
            .build();

        PFLOrderDAO saved = orderRepository.save(dao);
        return orderMapper.toDTO(saved);
    }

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
    public PFLOrderDTO updateStatus(String orderNumber, String status) {
        PFLOrderDAO dao = orderRepository.findByOrderNumber(orderNumber)
            .orElseThrow(() -> new RuntimeException("Order not found: " + orderNumber));
        dao.setStatus(status);
        dao.setUpdatedAt(Instant.now().getEpochSecond());
        return orderMapper.toDTO(orderRepository.save(dao));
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
