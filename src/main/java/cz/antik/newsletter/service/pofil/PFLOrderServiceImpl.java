package cz.antik.newsletter.service.pofil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.dao.PFLOrderDAO;
import cz.antik.newsletter.model.pofil.dao.PFLOrderItemDAO;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;
import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderItemDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLPaymentOptionDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;
import cz.antik.newsletter.model.pofil.mappers.PFLOrderMapper;
import cz.antik.newsletter.repository.pofil.PFLOrderRepository;
import cz.antik.newsletter.repository.pofil.PFLProductRepository;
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
    private final PFLProductRepository productRepository;
    private final PFLOrderMapper orderMapper;

    @Override
    public PFLOrderDTO createOrder(PFLCreateOrderRequest request) {
        PFLShippingOptionDTO shipping = SHIPPING_OPTIONS.stream()
            .filter(s -> s.getId() != null && s.getId().equals(request.getShippingOptionId()))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Invalid shippingOptionId: " + request.getShippingOptionId()));

        PFLPaymentOptionDTO payment = PAYMENT_OPTIONS.stream()
            .filter(p -> p.getId() != null && p.getId().equals(request.getPaymentOptionId()))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Invalid paymentOptionId: " + request.getPaymentOptionId()));

        // null quantity → default 1
        request.getItems().forEach(item -> {
            if (item.getQuantity() == null) item.setQuantity(1);
        });

        // Duplicate pofilId check
        Set<Integer> seen = new HashSet<>();
        List<Integer> duplicates = request.getItems().stream()
            .map(PFLOrderItemDTO::getPofilId)
            .filter(id -> !seen.add(id))
            .collect(Collectors.toList());
        if (!duplicates.isEmpty()) {
            throw new IllegalArgumentException("Duplicate pofilIds in order: " + duplicates);
        }

        // Delivery address validation
        if (Boolean.TRUE.equals(request.getDifferentDeliveryAddress())) {
            Map<String, String> deliveryFields = new LinkedHashMap<>();
            deliveryFields.put("deliveryName", request.getDeliveryName());
            deliveryFields.put("deliveryStreet", request.getDeliveryStreet());
            deliveryFields.put("deliveryCity", request.getDeliveryCity());
            deliveryFields.put("deliveryZip", request.getDeliveryZip());
            deliveryFields.put("deliveryCountry", request.getDeliveryCountry());
            List<String> missing = deliveryFields.entrySet().stream()
                .filter(e -> e.getValue() == null || e.getValue().isBlank())
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
            if (!missing.isEmpty()) {
                throw new IllegalArgumentException("Missing delivery address fields: " + missing);
            }
        }

        List<Integer> requestedPofilIds = request.getItems().stream()
            .map(PFLOrderItemDTO::getPofilId)
            .collect(Collectors.toList());

        Map<Integer, PFLProductDAO> productMap = productRepository.findByPofilIdIn(requestedPofilIds).stream()
            .collect(Collectors.toMap(PFLProductDAO::getPofilId, p -> p));

        List<Integer> unavailable = requestedPofilIds.stream()
            .filter(id -> {
                PFLProductDAO p = productMap.get(id);
                return p == null || !"FOR_SALE".equals(p.getAdminStatus()) || p.getStock() == null || p.getStock() <= 0;
            })
            .collect(Collectors.toList());

        if (!unavailable.isEmpty()) {
            throw new PFLOrderValidationException(unavailable);
        }

        List<PFLOrderItemDAO> items = request.getItems().stream()
            .map(itemDTO -> {
                PFLProductDAO product = productMap.get(itemDTO.getPofilId());
                return PFLOrderItemDAO.builder()
                    .pofilId(product.getPofilId())
                    .ident(product.getIdent())
                    .title(product.getTitle())
                    .price(calculateItemPrice(product))
                    .imageFrontUrl(product.getImageFrontUrl())
                    .quantity(itemDTO.getQuantity())
                    .build();
            })
            .collect(Collectors.toList());

        BigDecimal subtotal = items.stream()
            .map(i -> BigDecimal.valueOf(i.getPrice()).multiply(BigDecimal.valueOf(i.getQuantity())))
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(BigDecimal.valueOf(shipping.getCost()))
            .setScale(2, RoundingMode.HALF_UP);

        long now = Instant.now().getEpochSecond();
        String orderNumber = "PFL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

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
            .subtotal(subtotal.doubleValue())
            .total(total.doubleValue())
            .note(request.getNote())
            .termsAcceptedAt(now)
            .createdAt(now)
            .updatedAt(now)
            .build();

        PFLOrderDAO saved = orderRepository.save(dao);
        return orderMapper.toDTO(saved);
    }

    static double calculateItemPrice(PFLProductDAO product) {
        BigDecimal base = BigDecimal.valueOf(product.getPrice());
        if (product.getDiscount() != null && product.getDiscount() > 0) {
            BigDecimal factor = BigDecimal.valueOf(100 - product.getDiscount())
                .divide(BigDecimal.valueOf(100));
            return base.multiply(factor).setScale(2, RoundingMode.HALF_UP).doubleValue();
        }
        return base.setScale(2, RoundingMode.HALF_UP).doubleValue();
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

        order.setStatus("DELIVERED");
        order.setUpdatedAt(Instant.now().getEpochSecond());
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
