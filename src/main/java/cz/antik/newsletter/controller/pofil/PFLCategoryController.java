package cz.antik.newsletter.controller.pofil;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.model.pofil.dto.PFLCategoryDTO;
import cz.antik.newsletter.service.pofil.PFLCategoryService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/pofil/categories")
@RequiredArgsConstructor
public class PFLCategoryController {

    private final PFLCategoryService categoryService;

    @GetMapping
    public ResponseEntity<List<PFLCategoryDTO>> getCategories(
        @RequestParam(required = false) Integer parentId
    ) {
        return ResponseEntity.ok(categoryService.findByParentId(parentId));
    }

    @GetMapping("/by-slug/{slug}")
    public ResponseEntity<PFLCategoryDTO> getCategoryBySlug(@PathVariable String slug) {
        return categoryService.findBySlug(slug)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }
}
