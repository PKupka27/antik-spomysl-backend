package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Admin-only položka seznamu „Prodané“ — produkt z {@code pflProducts} s {@code adminStatus=SOLD}
 * a vyplněným {@code soldAt}. Záměrně oddělené od veřejného {@link PFLProductDTO}
 * (to nemá {@code soldAt} / {@code soldOrderNumber}). Neobsahuje žádné zákaznické údaje.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLSoldProductDTO {

    private Integer pofilId;
    private Integer ident;
    private String title;
    /** Zobrazené EUR (priceCzk / kurz, nahoru na celé centy). */
    private Double price;
    /** Hlavní cena v celých Kč (fallback round(price × kurz), když v DB chybí). */
    private Long priceCzk;
    private String imageFrontUrl;
    /** Epoch seconds jako string — stejně jako {@code PFLArchivedProductDTO.soldAt}. */
    private String soldAt;
    private String adminStatus;
    private Integer stock;
    private String soldOrderNumber;
    /** Vyplněno jen když {@code soldOrderNumber} chybí a produkt má {@code reservedOrders}. */
    private List<String> reservedOrders;
}
