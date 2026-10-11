package cz.antik.newsletter.model.pofil.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLShippingOptionDTO {

    private Integer id;
    private String name;
    private Double cost;
    @Builder.Default
    private String currency = "EUR";
}
