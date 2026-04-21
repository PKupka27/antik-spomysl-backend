package cz.antik.newsletter.service.artregional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.artregional.ARMotiveFilterInput;
import cz.antik.newsletter.model.artregional.dao.ARMotiveDAO;
import cz.antik.newsletter.model.artregional.dto.ARMotiveDTO;
import cz.antik.newsletter.model.artregional.mappers.ARMotiveMapper;
import cz.antik.newsletter.repository.artregional.ARMotiveRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ARMotiveServiceImpl implements ARMotiveService {

    Logger logger = LoggerFactory.getLogger(ARMotiveServiceImpl.class);

    private final ARMotiveRepository arMotiveRepository;
    private final ARMotiveMapper arMotiveMapper;

    public ARMotiveDTO convertToDTO(ARMotiveDAO arMotiveDAO) {
        return arMotiveMapper.toDTO(arMotiveDAO);
    }

    public ARMotiveDAO convertToDAO(ARMotiveDTO arMotiveDTO) {
        return arMotiveMapper.toDAO(arMotiveDTO);
    }

    @Override
    public List<ARMotiveDTO> getAllMotives() {
        return arMotiveRepository.findAll().stream()
            .map(arMotiveDAO -> convertToDTO(arMotiveDAO)).collect(Collectors.toList());
    }

    @Override
    public ARMotiveDTO createMotive(ARMotiveDTO motiveDTO) {
        var motiveToSave = convertToDAO(motiveDTO);
        return convertToDTO(arMotiveRepository.save(motiveToSave));
    }

    @Override
    public void deleteMotiveById(String id) {
        Optional<ARMotiveDAO> motiveToDelete = arMotiveRepository.findById(id);
        if(motiveToDelete.isPresent()) {
            arMotiveRepository.deleteById(id);
        } else {
            logger.info("AR Motive with id: %s does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("AR Motive with id: %s does not exist", id));
        }
    }

    @Override
    public ARMotiveDTO editMotive(String id, ARMotiveDTO motiveDTO) {
        Optional<ARMotiveDAO> motiveToEdit = arMotiveRepository.findById(id);
        if(motiveToEdit.isPresent()) {
            motiveToEdit.get().setTitle(motiveDTO.getTitle());
            return convertToDTO(arMotiveRepository.save(motiveToEdit.get()));
        } else {
            logger.info("AR Motive with id: %s does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("AR Motive with id: %s does not exist", id));
        }
    }

    @Override
    public Page<ARMotiveDTO> search(ARMotiveFilterInput filter, Pageable pageable, Sort sort) {
        Page<ARMotiveDAO> page = arMotiveRepository.search(filter, pageable, sort);
        return page.map(this::convertToDTO);
    }
}