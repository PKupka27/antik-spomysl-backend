package cz.antik.newsletter.service.artregional;

import java.util.List;

import cz.antik.newsletter.model.artregional.dto.ARCategoryDTO;

public interface ARCategoryService {

    List<ARCategoryDTO> getAllCategories();

    ARCategoryDTO createCategory(ARCategoryDTO category);

    ARCategoryDTO updateCategory(ARCategoryDTO category, String id);

    void deleteById(String id);

}
