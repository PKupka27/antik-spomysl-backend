package cz.antik.newsletter.model.antik;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Strukturované SEO atributy produktu (pro schema.org / AI výpisy).
 * Rozměry, cena a stav se sem záměrně nekopírují – mají vlastní pole u produktu.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeoAttributes {
    private String author;
    private String period;
    private String style;
    private String material;
    private String technique;
    private String origin;
    private String weight;
}
