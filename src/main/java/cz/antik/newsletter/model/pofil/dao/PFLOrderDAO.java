package cz.antik.newsletter.model.pofil.dao;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "pflOrders")
@CompoundIndex(def = "{'status': 1, 'createdAt': -1}")
public class PFLOrderDAO {

    @Id
    private String id;

    @Indexed(unique = true)
    private String orderNumber;

    private String variableSymbol;

    private String status; // PENDING, CONFIRMED, PROCESSING, SHIPPED, DELIVERED, CANCELLED

    // Customer
    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String customerCompany;

    // Billing address
    private String billingStreet;
    private String billingCity;
    private String billingZip;
    private String billingCountry;

    // Delivery address (null = same as billing)
    private String deliveryName;
    private String deliveryStreet;
    private String deliveryCity;
    private String deliveryZip;
    private String deliveryCountry;

    // Status history
    @Builder.Default
    private List<PFLStatusHistoryEntry> statusHistory = new ArrayList<>();

    // Items
    private List<PFLOrderItemDAO> items;

    // Shipping
    private Integer shippingOptionId;
    private String shippingName;
    private Double shippingCost;

    // Payment
    private Integer paymentOptionId;
    private String paymentName;

    // Totals (EUR)
    private Double subtotal;
    private Double total;

    /** ISO 4217 currency code; always "EUR" for new orders. */
    private String currency;

    /** EUR/CZK exchange rate snapshot at order creation time. */
    private Double exchangeRateEurCzk;

    /** Informational CZK total (total * exchangeRateEurCzk, rounded to whole Kč). */
    private Long totalCzk;

    /** VAT rate fraction (e.g. 0.21). 0.0 when seller is not a VAT payer. */
    private Double vatRate;

    /** VAT amount extracted from total (total * vatRate / (1 + vatRate)). 0.0 when not a payer. */
    private Double vatAmount;

    /** True when prices already include VAT (vatPayer mode). */
    private Boolean priceIncludesVat;

    private String note;

    private String trackingNumber;

    private Long termsAcceptedAt;

    private Long createdAt;
    private Long updatedAt;

    /** 32-char URL-safe Base64 token for unauthenticated customer order-status access. */
    private String accessToken;

    @Builder.Default
    private List<PFLEmailLogEntry> emailLog = new ArrayList<>();
}
