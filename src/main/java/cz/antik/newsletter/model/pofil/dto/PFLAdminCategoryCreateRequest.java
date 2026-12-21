package cz.antik.newsletter.model.pofil.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** POST /pofil/admin/categories. {@code parentId} null = nová hlavní (kořenová) kategorie. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminCategoryCreateRequest {

    @NotBlank(message = "Název (česky) je povinný.")
    @Size(max = 100, message = "Název může mít nejvýše 100 znaků.")
    private String nameCs;

    @Size(max = 100, message = "Název může mít nejvýše 100 znaků.")
    private String nameEn;

    @Size(max = 100, message = "Název může mít nejvýše 100 znaků.")
    private String nameDe;

    @Size(max = 100, message = "Název může mít nejvýše 100 znaků.")
    private String nameFr;

    private Integer parentId;

    /** Nepovinný ruční slug; jinak se vygeneruje z nameCs. */
    @Size(max = 100, message = "Slug může mít nejvýše 100 znaků.")
    @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$",
        message = "Slug smí obsahovat jen malá písmena bez diakritiky, číslice a jednoduché pomlčky.")
    private String slug;
}
