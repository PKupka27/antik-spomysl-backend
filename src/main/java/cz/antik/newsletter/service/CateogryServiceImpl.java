package cz.antik.newsletter.service;

import org.springframework.stereotype.Service;

import java.util.List;

import cz.antik.newsletter.model.Category;
import cz.antik.newsletter.repository.CategoryRepository;

@Service
public class CateogryServiceImpl implements CategoryService {

    CategoryRepository categoryRepository;

    public CateogryServiceImpl(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }

    @Override
    public Category createCategory(Category category) {
        return null;
    }

    @Override
    public Category updateCategory(Category category, String id) {
        return null;
    }
}
