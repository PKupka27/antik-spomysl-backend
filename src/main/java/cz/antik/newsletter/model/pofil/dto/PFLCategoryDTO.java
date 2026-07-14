package cz.antik.newsletter.model.pofil.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PFLCategoryDTO {

    private Integer id;

    private String nameCs;
    private String nameEn;
    private String nameDe;
    private String nameFr;

    private String slug;
    private Integer level;
    private Integer parentId;
    private Integer itemCount;

    private List<PFLCategoryDTO> children;
}
