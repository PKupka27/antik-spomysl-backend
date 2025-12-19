package cz.antik.newsletter.model.artregional.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class ARFilterOptions {
    private List<ARAuthorDTO> authors;
    private List<ARCategoryDTO> categories;
    private List<ARCategoryDTO> subcategories;
    private List<ARTechniqueDTO> techniques;
}