package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLCreateOrderRequest {

    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private String customerCompany;

    private String billingStreet;
    private String billingCity;
    private String billingZip;
    private String billingCountry;

    private Boolean differentDeliveryAddress;
    private String deliveryName;
    private String deliveryStreet;
    private String deliveryCity;
    private String deliveryZip;
    private String deliveryCountry;

    private List<PFLOrderItemDTO> items;

    private Integer shippingOptionId;
    private Integer paymentOptionId;

    private String note;
}
