package cz.antik.newsletter.service.pofil;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.pofil.dao.PFLCategoryDAO;
import cz.antik.newsletter.model.pofil.dto.PFLCategoryDTO;
import cz.antik.newsletter.model.pofil.mappers.PFLCategoryMapper;
import cz.antik.newsletter.repository.pofil.PFLCategoryRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PFLCategoryServiceImpl implements PFLCategoryService {

    private final PFLCategoryRepository categoryRepository;
    private final PFLCategoryMapper categoryMapper;

    @Override
    public List<PFLCategoryDTO> findByParentId(Integer parentId) {
        return categoryRepository.findByParentId(parentId).stream()
            .map(this::toDTOWithChildren)
            .collect(Collectors.toList());
    }

    @Override
    public List<PFLCategoryDTO> findAll() {
        return categoryRepository.findAll().stream()
            .map(categoryMapper::toDTO)
            .collect(Collectors.toList());
    }

    @Override
    public Optional<PFLCategoryDTO> findBySlug(String slug) {
        return categoryRepository.findFirstBySlug(slug)
            .map(this::toDTOWithChildren);
    }

    @Override
    public Optional<PFLCategoryDTO> findById(Integer id) {
        return categoryRepository.findById(id)
            .map(this::toDTOWithChildren);
    }

    private PFLCategoryDTO toDTOWithChildren(PFLCategoryDAO dao) {
        PFLCategoryDTO dto = categoryMapper.toDTO(dao);
        List<PFLCategoryDTO> children = categoryRepository.findByParentId(dao.getId()).stream()
            .map(categoryMapper::toDTO)
            .collect(Collectors.toList());
        dto.setChildren(children);
        return dto;
    }
}
