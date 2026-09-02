package cz.antik.newsletter.model.pofil.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLUserDTO {

    private Integer id;
    private Integer userId;
    private String name;
    private String company;
    private String street;
    private String city;
    private String zip;
    private String countryCode;
    private String country;
    private String language;
    private String currency;

    private String deliveryName;
    private String deliveryStreet;
    private String deliveryCity;
    private String deliveryZip;
    private String deliveryCountryCode;
    private String deliveryCountry;

    private String email;
    private String registeredAt;
    private String activatedAt;
    private String lastLoginAt;
    private Integer loginCount;
    private String discount;
}
