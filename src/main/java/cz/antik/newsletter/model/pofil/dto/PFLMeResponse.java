package cz.antik.newsletter.model.pofil.dto;

import lombok.Builder;
import lombok.Data;

/** Safe user payload returned by GET /pofil/auth/me — never includes password or tokens. */
@Data
@Builder
public class PFLMeResponse {

    private Integer id;
    private String name;
    private String email;
    private String company;
    private String street;
    private String city;
    private String zip;
    private String countryCode;
    private String country;
    private String phone;
    private String deliveryName;
    private String deliveryStreet;
    private String deliveryCity;
    private String deliveryZip;
    private String deliveryCountryCode;
    private String deliveryCountry;
}
