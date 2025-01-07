package cz.antik.newsletter.service.artregional;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.artregional.dao.ARAuthorDAO;
import cz.antik.newsletter.model.artregional.dto.ARAuthorDTO;
import cz.antik.newsletter.model.artregional.mappers.ARAuthorMapper;
import cz.antik.newsletter.repository.artregional.ARAuthorRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ARAuthorServiceImpl implements ARAuthorService {

    private final ARAuthorRepository authorRepository;

    private final ARAuthorMapper arAuthorMapper;

    public ARAuthorDTO convertToDTO(ARAuthorDAO arAuthorDAO) {
        return arAuthorMapper.toDTO(arAuthorDAO);
    }

    public ARAuthorDAO convertToDAO(ARAuthorDTO arAuthorDTO) {
        return arAuthorMapper.toDAO(arAuthorDTO);
    }

    @Override
    public List<ARAuthorDTO> getAllAuthors() {
        return authorRepository.findAll().stream()
            .map(arAuthorDAO -> convertToDTO(arAuthorDAO)).collect(Collectors.toList());
    }

    @Override
    public ARAuthorDTO createAuthor(ARAuthorDTO authorDTO) {
        var authorToSave = convertToDAO(authorDTO);
        return convertToDTO(authorRepository.save(authorToSave));
    }
}