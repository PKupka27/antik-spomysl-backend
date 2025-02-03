package cz.antik.newsletter.service.artregional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.artregional.dao.ARCategoryDAO;
import cz.antik.newsletter.model.artregional.dto.ARCategoryDTO;
import cz.antik.newsletter.model.artregional.mappers.ARCategoryMapper;
import cz.antik.newsletter.repository.artregional.ARCategoryRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ARCategoryServiceImpl implements ARCategoryService {

    private final ARCategoryRepository categoryRepository;
    private final ARCategoryMapper arCategoryMapper;


    @Override
    public List<ARCategoryDTO> getAllCategories() {
        return categoryRepository.findAll().stream()
            .map(this::convertToDTO)
            .collect(Collectors.toList());
    }

    @Override
    public ARCategoryDTO createCategory(ARCategoryDTO category) {
        if(category.getParentId() == null) {
            return convertToDTO(categoryRepository.save(convertToDAO(category)));
        } else {
            Optional<ARCategoryDAO> parentCat = categoryRepository.findById(category.getParentId());
            if (parentCat.isPresent()) {
                ARCategoryDAO newCat = new ARCategoryDAO();
                newCat.setTitle(category.getTitle());
                newCat.setParentId(category.getParentId());
                newCat = categoryRepository.save(newCat);

                parentCat.get().getSubcategories().add(newCat);
                categoryRepository.save(parentCat.get());
                return convertToDTO(newCat);
            } else {
                throw new ApiException(HttpStatus.NOT_FOUND, String.format("Category with id: %s does not exist", category.getParentId()));
            }
        }
    }

    @Override
    public ARCategoryDTO updateCategory(ARCategoryDTO category, String id) {
        Optional<ARCategoryDAO> categoryToEdit = categoryRepository.findById(id);
        if(categoryToEdit.isPresent()) {
            ARCategoryDAO cat = categoryToEdit.get();

            cat.setTitle(category.getTitle());

            if(category.getParentId() != null) {
                ARCategoryDAO mainCat = categoryRepository.findById(cat.getParentId()).get();

                mainCat.getSubcategories().stream()
                    .filter(c -> c.getId().equals(cat.getId()))
                    .forEach(c -> c.setTitle(category.getTitle()));
                categoryRepository.save(mainCat);
            }

            return convertToDTO(categoryRepository.save(cat));
        } else {
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("Category with id: %s does not exist", id));
        }    }

    @Override
    public void deleteById(String id) {
        var categoryToDelete = categoryRepository.findById(id);
        if (categoryToDelete.isPresent()) {
            var parentCategory = categoryRepository.findById(categoryToDelete.get().getParentId()).get();
            parentCategory.getSubcategories().remove(categoryToDelete.get());
            categoryRepository.save(parentCategory);
            categoryRepository.deleteById(id);
        } else {
            throw new IllegalArgumentException("Category not found with ID: " + id);
        }
    }

    public ARCategoryDTO convertToDTO(ARCategoryDAO arCategoryDAO) {
        return arCategoryMapper.toDTO(arCategoryDAO);
    }

    public ARCategoryDAO convertToDAO(ARCategoryDTO arCategoryDTO) {
        return arCategoryMapper.toDAO(arCategoryDTO);
    }
}