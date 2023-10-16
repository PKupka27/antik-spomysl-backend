package cz.antik.newsletter.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.model.Category;
import cz.antik.newsletter.service.CategoryService;

@RestController
@RequestMapping("/categories")
public class CategoryControrller extends BaseController {

    @Autowired
    CategoryService categoryService;

    @GetMapping
//    @PreAuthorize("hasRole('USER') or hasRole('MODERATOR') or hasRole('ADMIN')")
    public List<Category> getAllCategoires() {
        return categoryService.getAllCategories();
    }
}
