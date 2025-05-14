package cz.antik.newsletter.service.artregional;

import java.util.List;

import cz.antik.newsletter.model.artregional.dto.ARTechniqueDTO;

public interface ARTechniqueService {

    List<ARTechniqueDTO> getAllTechniques();

    ARTechniqueDTO createTechnique(ARTechniqueDTO techniqueDTO);

    void deleteTechniqueById(String id);

    ARTechniqueDTO editTechnique(String id, ARTechniqueDTO techniqueDTO);
}