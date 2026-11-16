package cz.antik.newsletter.model.pofil.dao;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLShippingCountryEntry {

    @NotBlank
    @Pattern(regexp = "^[A-Z]{2}$", message = "must be an ISO 3166-1 alpha-2 country code (2 uppercase letters)")
    private String code;

    @NotBlank
    private String name;

    @NotNull
    private Boolean enabled;

    private Integer sortOrder;

    /**
     * Map of shipping method ID (as String) → price in EUR.
     * Method 1 (personal pickup) is always available at 0.0 and must NOT appear here.
     * Example: {"2": 2.2, "3": 4.4}
     * Rates must be in [0, 1000] with at most 2 decimal places.
     */
    private Map<@Pattern(regexp = "^[2-9]\\d*$") String,
                @DecimalMin("0") @DecimalMax("1000") @Digits(integer = 4, fraction = 2) Double> rates;
}
