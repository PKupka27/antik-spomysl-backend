package cz.antik.newsletter.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

import cz.antik.newsletter.model.Category;
import cz.antik.newsletter.repository.CategoryRepository;

@Service
public class CateogryServiceImpl implements CategoryService {

    @Autowired
    CategoryRepository categoryRepository;

    @Override
    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }
}
