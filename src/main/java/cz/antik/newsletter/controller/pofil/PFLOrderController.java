package cz.antik.newsletter.controller.pofil;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.pofil.dto.PFLCreateOrderRequest;
import cz.antik.newsletter.model.pofil.dto.PFLOrderDTO;
import cz.antik.newsletter.model.pofil.dto.PFLOrderPageDTO;
import cz.antik.newsletter.model.pofil.dto.PFLPaymentOptionDTO;
import cz.antik.newsletter.model.pofil.dto.PFLShippingOptionDTO;
import cz.antik.newsletter.service.pofil.PFLOrderEmailService;
import cz.antik.newsletter.service.pofil.PFLOrderService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/orders")
@RequiredArgsConstructor
public class PFLOrderController {

    private final PFLOrderService orderService;
    private final PFLOrderEmailService orderEmailService;

    @PostMapping
    public ResponseEntity<PFLOrderDTO> createOrder(@Valid @RequestBody PFLCreateOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createOrder(request));
    }

    @GetMapping
    public ResponseEntity<PFLOrderPageDTO> getOrders(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "30") int size,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String q
    ) {
        PFLPageParams.validate(page, size);
        PFLPageParams.validateQuery(q);
        return ResponseEntity.ok(orderService.getOrders(page, size, status, q));
    }

    @GetMapping("/{orderNumber}")
    public ResponseEntity<PFLOrderDTO> getOrder(
        @PathVariable String orderNumber,
        @RequestParam(required = false) String token,
        Authentication authentication
    ) {
        boolean isAdmin = authentication != null &&
            authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        // Missing order and missing/wrong token both yield 404 so order numbers cannot be enumerated.
        return orderService.getOrderByNumber(orderNumber)
            .filter(order -> isAdmin || tokenMatches(token, order.getAccessToken()))
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** Constant-time token comparison. */
    static boolean tokenMatches(String provided, String expected) {
        if (provided == null || expected == null || expected.isEmpty()) return false;
        return MessageDigest.isEqual(
            provided.getBytes(StandardCharsets.UTF_8),
            expected.getBytes(StandardCharsets.UTF_8));
    }

    @PatchMapping("/{orderNumber}/status")
    public ResponseEntity<PFLOrderDTO> updateStatus(
        @PathVariable String orderNumber,
        @RequestBody Map<String, String> body
    ) {
        String sendEmailStr = body.get("sendEmail");
        boolean sendEmail = sendEmailStr == null || !"false".equalsIgnoreCase(sendEmailStr);
        return ResponseEntity.ok(orderService.updateStatus(
            orderNumber, body.get("status"), body.get("note"), body.get("trackingNumber"), sendEmail,
            body.get("emailText")));
    }

    /**
     * Sends a templated email to the customer. Body: {"templateKey": "ORDER_CONFIRMED"}.
     * Requires ADMIN role (enforced in WebSecurityConfig).
     */
    @PostMapping("/{orderNumber}/send-email")
    public ResponseEntity<Void> sendEmail(
        @PathVariable String orderNumber,
        @RequestBody Map<String, String> body
    ) {
        orderEmailService.sendOrderEmail(orderNumber, body.get("templateKey"));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{orderNumber}/complete")
    public ResponseEntity<PFLOrderDTO> completeOrder(@PathVariable String orderNumber) {
        return ResponseEntity.ok(orderService.completeOrder(orderNumber));
    }

    @GetMapping("/shipping-options")
    public ResponseEntity<List<PFLShippingOptionDTO>> getShippingOptions(
        @RequestParam(required = false) String country,
        HttpServletRequest request
    ) {
        return ResponseEntity.ok()
            .cacheControl(PFLCacheHeaders.publicCache(request, PFLCacheHeaders.CONFIG_BROWSER, PFLCacheHeaders.CONFIG_CDN))
            .body(orderService.getShippingOptions(country));
    }

    @GetMapping("/payment-options")
    public ResponseEntity<List<PFLPaymentOptionDTO>> getPaymentOptions(
        @RequestParam(required = false) Integer shippingOptionId,
        HttpServletRequest request
    ) {
        return ResponseEntity.ok()
            .cacheControl(PFLCacheHeaders.publicCache(request, PFLCacheHeaders.CONFIG_BROWSER, PFLCacheHeaders.CONFIG_CDN))
            .body(orderService.getPaymentOptions(shippingOptionId));
    }
}
