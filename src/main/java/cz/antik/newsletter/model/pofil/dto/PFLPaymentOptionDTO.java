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
public class PFLPaymentOptionDTO {

    private Integer id;
    private String name;
    /** true = bank transfer, false = cash. */
    private Boolean bankTransfer;
    /** Shipping option IDs this payment is compatible with; null = compatible with all. */
    private List<Integer> shippingOptionIds;
}
