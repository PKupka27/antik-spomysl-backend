package cz.antik.newsletter.model.pofil.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** POST /pofil/admin/categories/{id}/recount – výchozí apply=false (jen náhled). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminCategoryRecountRequest {

    private boolean apply;
    private boolean includeAncestors;
}
