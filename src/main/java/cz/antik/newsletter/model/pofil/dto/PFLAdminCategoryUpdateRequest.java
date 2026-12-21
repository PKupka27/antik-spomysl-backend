package cz.antik.newsletter.model.pofil.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * PATCH /pofil/admin/categories/{id}. Chybějící/null pole = beze změny. Prázdné nameEn/De/Fr = smazat pole.
 * Prázdný slug = nezadáno. {@code parentId} nelze nastavit na null (přesun na kořen není podporován).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminCategoryUpdateRequest {

    @Size(max = 100, message = "Název může mít nejvýše 100 znaků.")
    private String nameCs;

    @Size(max = 100, message = "Název může mít nejvýše 100 znaků.")
    private String nameEn;

    @Size(max = 100, message = "Název může mít nejvýše 100 znaků.")
    private String nameDe;

    @Size(max = 100, message = "Název může mít nejvýše 100 znaků.")
    private String nameFr;

    @Size(max = 100, message = "Slug může mít nejvýše 100 znaků.")
    @Pattern(regexp = "^$|^[a-z0-9]+(-[a-z0-9]+)*$",
        message = "Slug smí obsahovat jen malá písmena bez diakritiky, číslice a jednoduché pomlčky.")
    private String slug;

    /** Nový rodič (přesun ve stromu). */
    private Integer parentId;

    /** Potvrzení přepisu categoryIds u dotčených produktů při přesunu. */
    private Boolean confirmProductMove;
}
