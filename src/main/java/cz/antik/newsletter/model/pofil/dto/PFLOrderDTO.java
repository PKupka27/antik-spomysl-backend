package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import cz.antik.newsletter.model.pofil.dao.PFLStatusHistoryEntry;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLOrderDTO {

    private String id;
    private String orderNumber;
    private String variableSymbol;
    private String status;

    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String customerCompany;

    private String billingStreet;
    private String billingCity;
    private String billingZip;
    private String billingCountry;

    private String deliveryName;
    private String deliveryStreet;
    private String deliveryCity;
    private String deliveryZip;
    private String deliveryCountry;

    private List<PFLStatusHistoryEntry> statusHistory;
    private List<PFLOrderItemDTO> items;

    private Integer shippingOptionId;
    private String shippingName;
    private Double shippingCost;
    private Long shippingCostCzk;
    private String shippingCountry;

    private Integer paymentOptionId;
    private String paymentName;

    private Double subtotal;
    private Long subtotalCzk;
    private Double total;
    private String currency;
    private Double exchangeRateEurCzk;
    private Long totalCzk;
    private Double vatRate;
    private Double vatAmount;
    private Long vatAmountCzk;
    private Boolean priceIncludesVat;

    // VAT-included items breakdown (see PFLOrderDAO for field semantics)
    private Double vatItemsRate;
    private Double vatItemsGross;
    private Double vatItemsVat;
    private Double vatItemsBase;
    private Long vatItemsGrossCzk;
    private Long vatItemsVatCzk;
    private Long vatItemsBaseCzk;

    private String note;

    private String trackingNumber;

    private Long createdAt;
    private Long updatedAt;

    /** Returned on order creation so the customer can bookmark the confirmation URL. */
    private String accessToken;
}
