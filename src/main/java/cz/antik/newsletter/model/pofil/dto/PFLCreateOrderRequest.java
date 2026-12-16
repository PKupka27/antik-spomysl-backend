package cz.antik.newsletter.model.pofil.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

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

    @NotBlank
    @Size(max = 200)
    private String customerName;

    @NotBlank
    @Email
    @Size(max = 200)
    private String customerEmail;

    @NotBlank
    @Size(max = 200)
    private String customerPhone;

    @Size(max = 200)
    private String customerCompany;

    @NotBlank
    @Size(max = 200)
    private String billingStreet;

    @NotBlank
    @Size(max = 200)
    private String billingCity;

    @NotBlank
    @Size(max = 200)
    private String billingZip;

    @NotBlank
    @Size(max = 200)
    private String billingCountry;

    private Boolean differentDeliveryAddress;

    @Size(max = 200)
    private String deliveryName;

    @Size(max = 200)
    private String deliveryStreet;

    @Size(max = 200)
    private String deliveryCity;

    @Size(max = 200)
    private String deliveryZip;

    @Size(max = 200)
    private String deliveryCountry;

    @Valid
    @NotEmpty
    @Size(max = 200)
    private List<PFLOrderItemDTO> items;

    @NotNull
    private Integer shippingOptionId;

    @NotNull
    private Integer paymentOptionId;

    @Size(max = 2000)
    private String note;

    @NotNull(message = "Terms must be accepted")
    @AssertTrue(message = "Terms must be accepted")
    private Boolean termsAccepted;

    /** Display currency preference (EUR/CZK/USD). Stored only – all calculations are in CZK. */
    @Size(max = 3)
    private String displayCurrency;
}
