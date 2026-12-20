package cz.antik.newsletter.service.pofil;

import java.util.List;

import lombok.Getter;

/**
 * Konflikt při admin editaci pofil produktu → HTTP 409 (viz {@code PFLRestControllerAdvice}).
 * {@code code} jde do pole „error“, česká zpráva do „detail“, čísla objednávek do „orderNumbers“.
 */
@Getter
public class PFLProductConflictException extends RuntimeException {

    public static final String PRODUCT_HAS_ACTIVE_ORDER = "PRODUCT_HAS_ACTIVE_ORDER";
    public static final String PRODUCT_CHANGED = "PRODUCT_CHANGED";

    private final String code;
    private final String detail;
    private final List<String> orderNumbers;

    public PFLProductConflictException(String code, String detail, List<String> orderNumbers) {
        super(code + ": " + detail);
        this.code = code;
        this.detail = detail;
        this.orderNumbers = orderNumbers != null ? List.copyOf(orderNumbers) : List.of();
    }

    public static PFLProductConflictException activeOrder(List<String> orderNumbers) {
        return new PFLProductConflictException(PRODUCT_HAS_ACTIVE_ORDER,
            "Produkt má aktivní objednávku (" + String.join(", ", orderNumbers) + "). Sklad ani stav nelze měnit, "
                + "dokud se objednávka nedoručí nebo nestornuje.",
            orderNumbers);
    }

    public static PFLProductConflictException changed() {
        return new PFLProductConflictException(PRODUCT_CHANGED,
            "Produkt se mezitím změnil (nová objednávka nebo jiná úprava). Načtěte jej znovu a zkuste to znovu.",
            List.of());
    }
}
