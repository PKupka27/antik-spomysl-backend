package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Celý plochý seznam kategorií pro admin (bez stránkování, řazeno podle id). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminCategoryListDTO {

    private List<PFLAdminCategoryDTO> items;
    private long total;
}
