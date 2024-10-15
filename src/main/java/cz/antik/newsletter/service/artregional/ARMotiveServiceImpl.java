package cz.antik.newsletter.service.artregional;

import org.springframework.stereotype.Service;

import cz.antik.newsletter.model.artregional.dao.ARMotiveDAO;
import cz.antik.newsletter.model.artregional.dto.ARMotiveDTO;
import cz.antik.newsletter.model.artregional.mappers.ARMotiveMapper;
import cz.antik.newsletter.repository.artregional.ARMotiveRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ARMotiveServiceImpl implements ARMotiveService {

    private final ARMotiveRepository arMotiveRepository;
    private final ARMotiveMapper arMotiveMapper;

    public ARMotiveDTO convertToDTO(ARMotiveDAO arMotiveDAO) {
        return arMotiveMapper.toDTO(arMotiveDAO);
    }

    public ARMotiveDAO convertToDAO(ARMotiveDTO arMotiveDTO) {
        return arMotiveMapper.toDAO(arMotiveDTO);
    }
}
