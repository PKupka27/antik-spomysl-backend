package cz.antik.newsletter.service.artregional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.artregional.dao.ARTechniqueDAO;
import cz.antik.newsletter.model.artregional.dto.ARTechniqueDTO;
import cz.antik.newsletter.model.artregional.mappers.ARTechniqueMapper;
import cz.antik.newsletter.repository.artregional.ARTechniqueRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ARTechniqueServiceImpl implements ARTechniqueService {

    Logger logger = LoggerFactory.getLogger(ARTechniqueServiceImpl.class);

    private final ARTechniqueRepository arTechniqueRepository;
    private final ARTechniqueMapper arTechniqueMapper;

    public ARTechniqueDTO convertToDTO(ARTechniqueDAO arTechniqueDAO) {
        return arTechniqueMapper.toDTO(arTechniqueDAO);
    }

    public ARTechniqueDAO convertToDAO(ARTechniqueDTO arTechniqueDTO) {
        return arTechniqueMapper.toDAO(arTechniqueDTO);
    }

    @Override
    public List<ARTechniqueDTO> getAllTechniques() {
        return arTechniqueRepository.findAll().stream()
            .map(arTechniqueDAO -> convertToDTO(arTechniqueDAO)).collect(Collectors.toList());
    }

    @Override
    public ARTechniqueDTO createTechnique(ARTechniqueDTO techniqueDTO) {
        var techniqueToSave = convertToDAO(techniqueDTO);
        return convertToDTO(arTechniqueRepository.save(techniqueToSave));    }

    @Override
    public void deleteTechniqueById(String id) {
        Optional<ARTechniqueDAO> techniqueToDelete = arTechniqueRepository.findById(id);
        if(techniqueToDelete.isPresent()) {
            arTechniqueRepository.deleteById(id);
        } else {
            logger.info("AR Technique with id: %s does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("AR Technique with id: %s does not exist", id));
        }
    }

    @Override
    public ARTechniqueDTO editTechnique(String id, ARTechniqueDTO techniqueDTO) {
        Optional<ARTechniqueDAO> techniqueToEdit = arTechniqueRepository.findById(id);
        if(techniqueToEdit.isPresent()) {
            techniqueToEdit.get().setTitle(techniqueDTO.getTitle());
            return convertToDTO(arTechniqueRepository.save(techniqueToEdit.get()));
        } else {
            logger.info("AR Technique with id: %s does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("AR Technique with id: %s does not exist", id));
        }
    }
}