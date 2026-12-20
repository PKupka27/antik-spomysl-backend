package cz.antik.newsletter.model.pofil.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Tělo {@code PATCH /pofil/admin/products/{pofilId}}. Všechna pole nepovinná: chybějící/null = beze změny.
 * U nepovinných textů prázdný řetězec (po trim) = smazat pole z dokumentu. Nadbytečná pole v JSON
 * (price, priceEur, imageFrontUrl, …) se ignorují – třída je nemá.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminProductUpdateRequest {

    @Size(max = 300, message = "Název může mít nejvýše 300 znaků.")
    private String title;

    @Size(max = 5000, message = "Popis může mít nejvýše 5000 znaků.")
    private String description;

    @Min(value = 1, message = "Cena musí být alespoň 1 Kč.")
    @Max(value = 1_000_000, message = "Cena může být nejvýše 1 000 000 Kč.")
    private Long priceCzk;

    @Min(value = 0, message = "Sklad nesmí být záporný.")
    @Max(value = 9999, message = "Sklad může být nejvýše 9999.")
    private Integer stock;

    @Min(value = 0, message = "Sleva musí být 0–100 %.")
    @Max(value = 100, message = "Sleva musí být 0–100 %.")
    private Integer discount;

    @Pattern(regexp = "^(FOR_SALE|SOLD|HIDDEN)$", message = "Stav musí být FOR_SALE, SOLD nebo HIDDEN.")
    private String adminStatus;

    private Boolean vatIncluded;

    @Size(max = 100, message = "Období může mít nejvýše 100 znaků.")
    private String era;

    @Pattern(regexp = "^(excellent|very_good|good|fair)?$",
        message = "Stav pohlednice musí být excellent, very_good, good nebo fair.")
    private String condition;

    @Size(max = 200, message = "Lokalita může mít nejvýše 200 znaků.")
    private String location;

    @Size(max = 200, message = "Vydavatel může mít nejvýše 200 znaků.")
    private String publisher;

    @Size(max = 200, message = "Fotograf může mít nejvýše 200 znaků.")
    private String photographer;

    @Pattern(regexp = "(?i)^(mf|vf)?$", message = "Technika musí být mf nebo vf.")
    private String technique;

    /** Hlavní kategorie (musí existovat v pflCategories). */
    private Integer categoryId;

    /** Vedlejší kategorie – vždy celý nový seznam; max 10, bez duplicit a bez categoryId. */
    @Size(max = 10, message = "Vedlejších kategorií může být nejvýše 10.")
    private List<Integer> extraCategoryIds;
}
