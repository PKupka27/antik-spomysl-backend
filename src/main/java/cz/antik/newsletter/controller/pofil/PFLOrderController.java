package cz.antik.newsletter.controller.pofil;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderEmailRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLPaymentOptionDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;
import cz.antik.newsletter.service.pofil.PFLOrderEmailService;
import cz.antik.newsletter.service.pofil.PFLOrderService;
import cz.antik.newsletter.service.pofil.PFLOrderValidationException;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/orders")
@RequiredArgsConstructor
public class PFLOrderController {

    private final PFLOrderService orderService;
    private final PFLOrderEmailService orderEmailService;

    @PostMapping
    public ResponseEntity<PFLOrderDTO> createOrder(@Valid @RequestBody PFLCreateOrderRequest request) {
        return ResponseEntity.ok(orderService.createOrder(request));
    }

    @GetMapping
    public ResponseEntity<PFLOrderPageDTO> getOrders(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "30") int size,
        @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(orderService.getOrders(page, size, status));
    }

    @GetMapping("/{orderNumber}")
    public ResponseEntity<PFLOrderDTO> getOrder(@PathVariable String orderNumber) {
        return orderService.getOrderByNumber(orderNumber)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{orderNumber}/status")
    public ResponseEntity<PFLOrderDTO> updateStatus(
        @PathVariable String orderNumber,
        @RequestBody Map<String, String> body
    ) {
        return ResponseEntity.ok(orderService.updateStatus(
            orderNumber, body.get("status"), body.get("note")));
    }

    @PostMapping("/{orderNumber}/send-email")
    public ResponseEntity<Void> sendEmail(
        @PathVariable String orderNumber,
        @RequestBody PFLOrderEmailRequest request
    ) {
        orderEmailService.sendOrderEmail(orderNumber, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{orderNumber}/complete")
    public ResponseEntity<PFLOrderDTO> completeOrder(@PathVariable String orderNumber) {
        return ResponseEntity.ok(orderService.completeOrder(orderNumber));
    }

    @GetMapping("/shipping-options")
    public ResponseEntity<List<PFLShippingOptionDTO>> getShippingOptions() {
        return ResponseEntity.ok(orderService.getShippingOptions());
    }

    @GetMapping("/payment-options")
    public ResponseEntity<List<PFLPaymentOptionDTO>> getPaymentOptions() {
        return ResponseEntity.ok(orderService.getPaymentOptions());
    }

    @ExceptionHandler(PFLOrderValidationException.class)
    public ResponseEntity<Map<String, Object>> handleOrderValidation(PFLOrderValidationException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "PRODUCTS_UNAVAILABLE");
        body.put("pofilIds", ex.getUnavailablePofilIds());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleInvalidTransition(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
    }
}
