package cz.antik.newsletter.controller.artregional;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.artregional.dto.ARCategoryDTO;
import cz.antik.newsletter.service.artregional.ARCategoryService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/categories")
@RequiredArgsConstructor
public class ARCategoryController extends BaseController {

    private final ARCategoryService categoryService;

    @GetMapping
    public List<ARCategoryDTO> getAllCategories() {
        return categoryService.getAllCategories();
    }

    @PatchMapping("/{id}")
    public ARCategoryDTO updateCategory(@RequestBody ARCategoryDTO category, @PathVariable String id) {
        return categoryService.updateCategory(category, id);
    }

    @PostMapping
    public ARCategoryDTO createCategory(@RequestBody ARCategoryDTO category) {
        return categoryService.createCategory(category);
    }

    @DeleteMapping("/{id}")
    public void deleteCategory(@PathVariable String id) {
        this.categoryService.deleteById(id);
    }
}