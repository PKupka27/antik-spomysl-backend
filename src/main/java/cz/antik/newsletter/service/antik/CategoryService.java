package cz.antik.newsletter.service.antik;

import java.util.List;

import cz.antik.newsletter.model.antik.Category;

public interface CategoryService {
    List<Category> getAllCategories();

    Category createCategory(Category category);

    Category updateCategory(Category category, String id);

    void deleteById(String id);
}