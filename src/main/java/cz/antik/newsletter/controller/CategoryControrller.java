package cz.antik.newsletter.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.model.Category;
import cz.antik.newsletter.service.CategoryService;

@RestController
@RequestMapping("/categories")
@CrossOrigin(origins = {"http://antik-spomysl-newsletter.s3-website.eu-north-1.amazonaws.com/", "http://localhost:4200"})
public class CategoryControrller {

    @Autowired
    CategoryService categoryService;

    @GetMapping
    public List<Category> getAllCategoires() {
        return categoryService.getAllCategories();
    }
}
