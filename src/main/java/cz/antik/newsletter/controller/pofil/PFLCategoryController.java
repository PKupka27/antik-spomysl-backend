package cz.antik.newsletter.controller.pofil;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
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

    private static CacheControl cache(HttpServletRequest request) {
        return PFLCacheHeaders.publicCache(request, PFLCacheHeaders.CATEGORY_BROWSER, PFLCacheHeaders.CATEGORY_CDN);
    }

    private static <T> ResponseEntity<T> ok(HttpServletRequest request, T body) {
        return ResponseEntity.ok().cacheControl(cache(request)).body(body);
    }

    @GetMapping
    public ResponseEntity<List<PFLCategoryDTO>> getCategories(
        @RequestParam(required = false) Integer parentId,
        HttpServletRequest request
    ) {
        return ok(request, categoryService.findByParentId(parentId));
    }

    @GetMapping("/all")
    public ResponseEntity<List<PFLCategoryDTO>> getAllCategories(HttpServletRequest request) {
        return ok(request, categoryService.findAll());
    }

    @GetMapping("/by-slug/{slug}")
    public ResponseEntity<PFLCategoryDTO> getCategoryBySlug(@PathVariable String slug, HttpServletRequest request) {
        return categoryService.findBySlug(slug)
            .map(dto -> ok(request, dto))
            .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PFLCategoryDTO> getCategoryById(@PathVariable Integer id, HttpServletRequest request) {
        return categoryService.findById(id)
            .map(dto -> ok(request, dto))
            .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/path")
    public ResponseEntity<List<PFLCategoryDTO>> getCategoryPath(@PathVariable Integer id, HttpServletRequest request) {
        return ok(request, categoryService.findAncestors(id));
    }

    @GetMapping("/by-slug/{slug}/all")
    public ResponseEntity<List<PFLCategoryDTO>> getAllCategoriesBySlug(@PathVariable String slug, HttpServletRequest request) {
        return ok(request, categoryService.findAllBySlug(slug));
    }
}
