package cz.antik.newsletter.controller.pofil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import cz.antik.newsletter.service.pofil.PFLAuthException;
import cz.antik.newsletter.service.pofil.PFLCategoryConflictException;
import cz.antik.newsletter.service.pofil.PFLNotFoundException;
import cz.antik.newsletter.service.pofil.PFLOrderValidationException;
import cz.antik.newsletter.service.pofil.PFLPaymentNotAvailableException;
import cz.antik.newsletter.service.pofil.PFLProductConflictException;
import cz.antik.newsletter.service.pofil.PFLShippingNotAvailableException;

@RestControllerAdvice(basePackages = "cz.antik.newsletter.controller.pofil")
public class PFLRestControllerAdvice {

    private static final Logger logger = LoggerFactory.getLogger(PFLRestControllerAdvice.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
            .forEach(err -> fields.putIfAbsent(err.getField(), err.getDefaultMessage()));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "VALIDATION");
        body.put("fields", fields);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(PFLOrderValidationException.class)
    public ResponseEntity<Map<String, Object>> handleOrderValidation(PFLOrderValidationException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "PRODUCTS_UNAVAILABLE");
        body.put("pofilIds", ex.getUnavailablePofilIds());
        body.put("availableStock", ex.getAvailableStock());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    @ExceptionHandler(PFLAuthException.class)
    public ResponseEntity<Map<String, String>> handleAuth(PFLAuthException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(PFLNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(PFLNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }

    /** Admin editace produktu: aktivní objednávka / souběžná změna → 409 (lidský text v „detail“). */
    @ExceptionHandler(PFLProductConflictException.class)
    public ResponseEntity<Map<String, Object>> handleProductConflict(PFLProductConflictException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", ex.getCode());
        body.put("detail", ex.getDetail());
        if (ex.getOrderNumbers() != null && !ex.getOrderNumbers().isEmpty()) {
            body.put("orderNumbers", ex.getOrderNumbers());
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    /** Admin správa kategorií: kategorie se používá / přesun vyžaduje potvrzení / … → 409 (lidský text v „detail“). */
    @ExceptionHandler(PFLCategoryConflictException.class)
    public ResponseEntity<Map<String, Object>> handleCategoryConflict(PFLCategoryConflictException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", ex.getCode());
        body.put("detail", ex.getDetail());
        ex.getExtra().forEach(body::putIfAbsent);
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    @ExceptionHandler(PFLShippingNotAvailableException.class)
    public ResponseEntity<Map<String, String>> handleShippingNotAvailable(PFLShippingNotAvailableException ex) {
        return ResponseEntity.badRequest().body(errorWithDetail("SHIPPING_NOT_AVAILABLE",
            ex.getMessage(), DEFAULT_SHIPPING_DETAIL));
    }

    // NB: the human text goes to "detail", never "message" — the old FE reads body.message ?? body.error
    // and branches on the PAYMENT_NOT_AVAILABLE / SHIPPING_NOT_AVAILABLE code.
    @ExceptionHandler(PFLPaymentNotAvailableException.class)
    public ResponseEntity<Map<String, String>> handlePaymentNotAvailable(PFLPaymentNotAvailableException ex) {
        return ResponseEntity.badRequest().body(errorWithDetail("PAYMENT_NOT_AVAILABLE",
            ex.getMessage(), DEFAULT_PAYMENT_DETAIL));
    }

    static final String DEFAULT_SHIPPING_DETAIL = "Pro zvolenou zemi tento způsob dopravy nenabízíme.";
    static final String DEFAULT_PAYMENT_DETAIL = "Zvolený způsob platby není pro tuto dopravu dostupný.";

    private static Map<String, String> errorWithDetail(String error, String detail, String fallback) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("error", error);
        body.put("detail", detail != null && !detail.isBlank() ? detail : fallback);
        return body;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleConflict(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpected(Exception ex) {
        String traceId = UUID.randomUUID().toString();
        logger.error("Unexpected error in pofil controller [traceId={}]", traceId, ex);
        Map<String, String> body = new LinkedHashMap<>();
        body.put("error", "INTERNAL");
        body.put("traceId", traceId);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }
}
