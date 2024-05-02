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
        Optional<Category> parentCat = categoryRepository.findById(category.getParentId());
        if (parentCat.isPresent()) {
            Category newCat = new Category();
            newCat.setTitle(category.getTitle());
            newCat.setParentId(category.getParentId());
            newCat = categoryRepository.save(newCat);

            parentCat.get().getSubcategories().add(newCat);
            categoryRepository.save(parentCat.get());
            return newCat;
        } else {
            logger.info("Category with id: %s does not exist", category.getParentId());
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("Category with id: %s does not exist", category.getParentId()));
        }
    }

    @Override
    public Category updateCategory(Category category, String id) {
        Optional<Category> categoryToEdit = categoryRepository.findById(id);
        if(categoryToEdit.isPresent()) {
            Category cat = categoryToEdit.get();

            Category mainCat = categoryRepository.findById(cat.getParentId()).get();

            cat.setTitle(category.getTitle());

            mainCat.getSubcategories().stream()
                .filter(c -> c.getId().equals(cat.getId()))
                .forEach(c -> c.setTitle(category.getTitle()));

            categoryRepository.save(mainCat);
            return categoryRepository.save(cat);
        } else {
            logger.info("Category with id: %s does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("Category with id: %s does not exist", id));
        }
    }

    @Override
    public void deleteById(String id) {
        Optional<Category> categoryToDelete = categoryRepository.findById(id);
        if(categoryToDelete.isPresent()) {
            Optional<Category> mainCategory = categoryRepository.findById(categoryToDelete.get().getParentId());
            mainCategory.get().getSubcategories().removeIf(category -> category.getId().equals(categoryToDelete.get().getId()));
            categoryRepository.save(mainCategory.get());
            categoryRepository.deleteById(id);
        } else {
            logger.info("Category with id: %s does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("Category with id: %s does not exist", id));
        }

    }
}
