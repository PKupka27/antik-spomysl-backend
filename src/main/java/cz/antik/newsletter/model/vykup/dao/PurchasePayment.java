package cz.antik.newsletter.model.vykup.dao;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchasePayment {

    private PaymentMethod method;
    /** Povinný pro TRANSFER. */
    private String bankAccount;
    /** Součet price všech položek v celých Kč; počítá server. */
    private Long totalAmount;
}
