package cz.antik.newsletter.model.antik;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Perzistentní tvar alt textu obrázku v MongoDB.
 * API (Product) vystavuje imageAlts jako mapu url→alt; v DB se ukládá jako seznam,
 * protože URL obsahují tečky, které Spring Data MongoDB v klíčích mapy nepovolí.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImageAlt {
    private String url;
    private String alt;
}
