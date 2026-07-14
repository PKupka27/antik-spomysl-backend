package cz.antik.newsletter.service.pofil;

import java.util.List;
import java.util.Optional;

import cz.antik.newsletter.model.pofil.dto.PFLCategoryDTO;

public interface PFLCategoryService {

    List<PFLCategoryDTO> findByParentId(Integer parentId);

    List<PFLCategoryDTO> findAll();

    Optional<PFLCategoryDTO> findBySlug(String slug);

    Optional<PFLCategoryDTO> findById(Integer id);
}
