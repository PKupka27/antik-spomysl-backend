package cz.antik.newsletter.model.pofil.dao;

import org.springframework.data.annotation.Id;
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

    // Totals (CZK)
    private Double subtotal;
    private Double total;

    private String note;

    private Long termsAcceptedAt;

    private Long createdAt;
    private Long updatedAt;
}
