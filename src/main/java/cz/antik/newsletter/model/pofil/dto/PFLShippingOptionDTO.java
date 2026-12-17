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
    /** Zobrazené EUR = eurFromCzk(costCzk), nahoru na celé centy. */
    private Double cost;
    /** Cena dopravy v celých Kč (hlavní). */
    private Long costCzk;
    /** Měna pole {@link #cost} (zobrazené EUR); hlavní částka je {@link #costCzk}. */
    @Builder.Default
    private String currency = "EUR";
}
