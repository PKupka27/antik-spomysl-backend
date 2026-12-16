package cz.antik.newsletter.model.pofil.dao;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLOrderItemDAO {

    private Integer pofilId;
    private Integer ident;
    private String title;
    /** Zobrazené EUR položky (eurFromCzk(priceCzk)); u starých EUR objednávek původní EUR. */
    private Double price;
    /** Cena položky v celých Kč (po slevě), snapshot ze serveru. null = stará EUR objednávka. */
    private Long priceCzk;
    private String imageFrontUrl;
    private Integer quantity;
    /** Snapshot of product.vatIncluded at order creation time. null is treated as false. */
    private Boolean vatIncluded;
}
