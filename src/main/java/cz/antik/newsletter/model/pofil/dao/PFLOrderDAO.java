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
    /** Odvozené zobrazené EUR (nahoru na celé centy) u CZK objednávek; u starých EUR objednávek původní EUR. */
    private Double shippingCost;
    /** Poštovné v celých Kč (CZK objednávky). */
    private Long shippingCostCzk;
    /** ISO 3166-1 alpha-2 country code used to look up the shipping rate (snapshot). */
    private String shippingCountry;

    // Payment
    private Integer paymentOptionId;
    private String paymentName;

    // Totals — Odvozené zobrazené EUR (nahoru na celé centy) u CZK objednávek; u starých EUR objednávek původní EUR.
    private Double subtotal;
    private Double total;

    /** Σ priceCzk × qty v celých Kč (CZK objednávky). */
    private Long subtotalCzk;

    /** ISO 4217: CZK pro nové objednávky; EUR/null = starší. */
    private String currency;

    /** EUR/CZK exchange rate snapshot at order creation time. */
    private Double exchangeRateEurCzk;

    /**
     * Částka k úhradě v Kč (hlavní). U CZK objednávek subtotalCzk + shippingCostCzk;
     * u starých EUR objednávek round(total × exchangeRateEurCzk).
     */
    private Long totalCzk;

    /** VAT rate fraction (e.g. 0.21). 0.0 when seller is not a VAT payer. */
    private Double vatRate;

    /** VAT amount extracted from total (total * vatRate / (1 + vatRate)). 0.0 when not a payer. */
    private Double vatAmount;

    /** DPH v Kč: round(totalCzk × r / (1 + r)) HALF_UP; null když prodejce není plátce nebo stará objednávka. */
    private Long vatAmountCzk;

    /** True when prices already include VAT (vatPayer mode). */
    private Boolean priceIncludesVat;

    // ── VAT-included items breakdown (snapshot; independent of global vatPayer flag) ──
    /** VAT rate used for vatIncluded items (always app.pofil.vat-rate, e.g. 0.21). */
    private Double vatItemsRate;
    /** Gross EUR sum of items with vatIncluded=true (Σ price×qty), scale 2. */
    private Double vatItemsGross;
    /** VAT EUR extracted from vatItemsGross (gross × rate / (1+rate)), scale 2. */
    private Double vatItemsVat;
    /** Tax base EUR (vatItemsGross − vatItemsVat), scale 2. */
    private Double vatItemsBase;
    /** Gross CZK (round(vatItemsGross × exchangeRateEurCzk)). */
    private Long vatItemsGrossCzk;
    /** VAT CZK (round(vatItemsGrossCzk × rate / (1+rate))). */
    private Long vatItemsVatCzk;
    /** Tax base CZK (vatItemsGrossCzk − vatItemsVatCzk). */
    private Long vatItemsBaseCzk;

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
