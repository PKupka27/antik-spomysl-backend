package cz.antik.newsletter.controller.artregional;

import cz.antik.newsletter.model.artregional.dto.ARAuthorDTO;
import cz.antik.newsletter.model.artregional.dto.ARCategoryDTO;
import cz.antik.newsletter.model.artregional.dto.ARFilterOptions;
import cz.antik.newsletter.model.artregional.dto.ARTechniqueDTO;
import cz.antik.newsletter.service.artregional.ARAuthorService;
import cz.antik.newsletter.service.artregional.ARCategoryService;
import cz.antik.newsletter.service.artregional.ARTechniqueService;
import lombok.RequiredArgsConstructor;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class ARFilterResolver {

    private final ARAuthorService authorService;
    private final ARCategoryService categoryService;
    private final ARTechniqueService techniqueService;

    @QueryMapping
    public ARFilterOptions filterOptions() {
        List<ARAuthorDTO> authors = authorService.getAllAuthors();
        List<ARCategoryDTO> allCategories = categoryService.getAllCategories();

        List<ARCategoryDTO> categories = allCategories.stream()
            .filter(c -> c.getParentId() == null)
            .toList();

        List<ARCategoryDTO> subcategories = allCategories.stream()
            .filter(c -> c.getParentId() != null)
            .toList();

        List<ARTechniqueDTO> techniques = techniqueService.getAllTechniques();

        return new ARFilterOptions(authors, categories, subcategories, techniques);
    }
}