package cz.antik.newsletter.model.pofil.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLOrderItemDTO {

    @NotNull
    private Integer pofilId;

    private Integer ident;
    private String title;
    /** Zobrazené EUR položky; hodnota od klienta se ignoruje. */
    private Double price;
    /** Cena v celých Kč – snapshot ze serveru, hodnota od klienta se ignoruje. */
    private Long priceCzk;
    private String imageFrontUrl;
    /** Snapshot from product — value sent by client is ignored. */
    private Boolean vatIncluded;

    // null is treated as 1 in service; stock guards the upper limit
    @Positive
    @Max(999)
    private Integer quantity;
}
