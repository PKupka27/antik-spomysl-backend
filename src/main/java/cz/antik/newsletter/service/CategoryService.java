package cz.antik.newsletter.service;

import java.util.List;

import cz.antik.newsletter.model.Category;

public interface CategoryService {
    List<Category> getAllCategories();

    Category createCategory(Category category);

    Category updateCategory(Category category, String id);

    Category addNewSubcategory(String parentId, Category subcategory);
}
