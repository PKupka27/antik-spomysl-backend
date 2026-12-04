package cz.antik.newsletter.model.antik;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Jedna otázka/odpověď pro SEO FAQ produktu (FAQPage schema). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeoFaqItem {
    private String question;
    private String answer;
}
