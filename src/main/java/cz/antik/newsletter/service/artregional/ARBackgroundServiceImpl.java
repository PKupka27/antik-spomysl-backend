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
import cz.antik.newsletter.model.artregional.ARBackgroundFilterInput;
import cz.antik.newsletter.model.artregional.dao.ARBackgroundDAO;
import cz.antik.newsletter.model.artregional.dto.ARBackgroundDTO;
import cz.antik.newsletter.model.artregional.mappers.ARBackgroundMapper;
import cz.antik.newsletter.repository.artregional.ARBackgroundRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ARBackgroundServiceImpl implements ARBackgroundService {

    Logger logger = LoggerFactory.getLogger(ARBackgroundServiceImpl.class);

    private final ARBackgroundRepository arBackgroundRepository;
    private final ARBackgroundMapper arBackgroundMapper;

    public ARBackgroundDTO convertToDTO(ARBackgroundDAO arBackgroundDAO) {
        return arBackgroundMapper.toDTO(arBackgroundDAO);
    }

    public ARBackgroundDAO convertToDAO(ARBackgroundDTO arBackgroundDTO) {
        return arBackgroundMapper.toDAO(arBackgroundDTO);
    }

    @Override
    public List<ARBackgroundDTO> getAllBackgrounds() {
        return arBackgroundRepository.findAll().stream()
            .map(arBackgroundDAO -> convertToDTO(arBackgroundDAO)).collect(Collectors.toList());
    }

    @Override
    public ARBackgroundDTO createBackground(ARBackgroundDTO backgroundDTO) {
        var backgroundToSave = convertToDAO(backgroundDTO);
        return convertToDTO(arBackgroundRepository.save(backgroundToSave));
    }

    @Override
    public void deleteBackgroundById(String id) {
        Optional<ARBackgroundDAO> backgroundToDelete = arBackgroundRepository.findById(id);
        if(backgroundToDelete.isPresent()) {
            arBackgroundRepository.deleteById(id);
        } else {
            logger.info("AR Background with id: %s does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("AR Background with id: %s does not exist", id));
        }
    }

    @Override
    public ARBackgroundDTO editBackground(String id, ARBackgroundDTO backgroundDTO) {
        Optional<ARBackgroundDAO> backgroundToEdit = arBackgroundRepository.findById(id);
        if (backgroundToEdit.isPresent()) {
            backgroundToEdit.get().setTitle(backgroundDTO.getTitle());
            return convertToDTO(arBackgroundRepository.save(backgroundToEdit.get()));
        } else {
            logger.info("AR Background with id: %s does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("AR Background with id: %s does not exist", id));
        }
    }

    @Override
    public Page<ARBackgroundDTO> search(ARBackgroundFilterInput filter, Pageable pageable, Sort sort) {
        Page<ARBackgroundDAO> page = arBackgroundRepository.search(filter, pageable, sort);
        return page.map(this::convertToDTO);
    }
}