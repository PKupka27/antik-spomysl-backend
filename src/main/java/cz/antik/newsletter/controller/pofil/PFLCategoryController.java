package cz.antik.newsletter.controller.pofil;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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

    @GetMapping("/all")
    public ResponseEntity<List<PFLCategoryDTO>> getAllCategories() {
        return ResponseEntity.ok(categoryService.findAll());
    }

    @GetMapping("/by-slug/{slug}")
    public ResponseEntity<PFLCategoryDTO> getCategoryBySlug(@PathVariable String slug) {
        return categoryService.findBySlug(slug)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PFLCategoryDTO> getCategoryById(@PathVariable Integer id) {
        return categoryService.findById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/path")
    public ResponseEntity<List<PFLCategoryDTO>> getCategoryPath(@PathVariable Integer id) {
        return ResponseEntity.ok(categoryService.findAncestors(id));
    }

    @GetMapping("/by-slug/{slug}/all")
    public ResponseEntity<List<PFLCategoryDTO>> getAllCategoriesBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(categoryService.findAllBySlug(slug));
    }
}
