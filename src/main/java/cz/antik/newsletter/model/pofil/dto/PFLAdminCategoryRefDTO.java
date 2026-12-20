package cz.antik.newsletter.model.pofil.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Odkaz na kategorii v admin DTO produktu (vedlejší kategorie). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLAdminCategoryRefDTO {

    private Integer id;
    private String nameCs;
}
