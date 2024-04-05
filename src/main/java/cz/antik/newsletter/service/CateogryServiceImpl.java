package cz.antik.newsletter.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.Category;
import cz.antik.newsletter.repository.CategoryRepository;

@Service
public class CateogryServiceImpl implements CategoryService {

    Logger logger = LoggerFactory.getLogger(CateogryServiceImpl.class);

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

    @Override
    public Category addNewSubcategory(String parentId, Category newSubcategory) {
        Optional<Category> parentCat = categoryRepository.findById(parentId);
        if (parentCat.isPresent()) {
            Category newCat = new Category();
            newCat.setTitle(newSubcategory.getTitle());
            newCat.setParentId(parentCat.get().getId());

            parentCat.get().getSubcategories().add(newCat);
            categoryRepository.save(parentCat.get());
            return categoryRepository.save(newCat);
        } else {
            logger.info("Category with id: %s does not exist", parentId);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("Category with id: %s does not exist", parentId));
        }
    }
}
