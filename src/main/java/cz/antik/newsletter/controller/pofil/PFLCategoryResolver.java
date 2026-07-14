package cz.antik.newsletter.controller.pofil;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.List;

import cz.antik.newsletter.model.pofil.dto.PFLCategoryDTO;
import cz.antik.newsletter.service.pofil.PFLCategoryService;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class PFLCategoryResolver {

    private final PFLCategoryService categoryService;

    @QueryMapping
    public List<PFLCategoryDTO> pflCategories(@Argument Integer parentId) {
        return categoryService.findByParentId(parentId);
    }

    @QueryMapping
    public PFLCategoryDTO pflCategory(@Argument String slug) {
        return categoryService.findBySlug(slug).orElse(null);
    }
}
