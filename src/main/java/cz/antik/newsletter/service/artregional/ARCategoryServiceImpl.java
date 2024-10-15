package cz.antik.newsletter.service.artregional;

import org.springframework.stereotype.Service;

import java.util.List;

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
        return List.of();
    }

    @Override
    public ARCategoryDTO createCategory(ARCategoryDTO category) {
        return null;
    }

    @Override
    public ARCategoryDTO updateCategory(ARCategoryDTO category, String id) {
        return null;
    }

    @Override
    public void deleteById(String id) {

    }

    public ARCategoryDTO convertToDTO(ARCategoryDAO arCategoryDAO) {
        return arCategoryMapper.toDTO(arCategoryDAO);
    }

    public ARCategoryDAO convertToDAO(ARCategoryDTO arCategoryDTO) {
        return arCategoryMapper.toDAO(arCategoryDTO);
    }
}
