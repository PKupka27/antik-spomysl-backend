package cz.antik.newsletter.model.pofil.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Výsledek PATCH /pofil/admin/categories/{id}; {@code plan} jen při změně parentId. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminCategoryUpdateResult {

    private PFLAdminCategoryDTO category;
    private boolean moved;
    private PFLAdminCategoryMovePlan plan;
}
