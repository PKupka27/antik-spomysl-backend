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

import cz.antik.newsletter.model.artregional.ARAuthorFilterInput;
import cz.antik.newsletter.exception.ApiException;
import cz.antik.newsletter.model.artregional.dao.ARAuthorDAO;
import cz.antik.newsletter.model.artregional.dto.ARAuthorDTO;
import cz.antik.newsletter.model.artregional.mappers.ARAuthorMapper;
import cz.antik.newsletter.repository.artregional.ARAuthorRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ARAuthorServiceImpl implements ARAuthorService {

    Logger logger = LoggerFactory.getLogger(ARAuthorServiceImpl.class);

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

    @Override
    public void deleteAuthorById(String id) {
        Optional<ARAuthorDAO> authorToDelete = authorRepository.findById(id);
        if(authorToDelete.isPresent()) {
            authorRepository.deleteById(id);
        } else {
            logger.info("AR Author with id: %s does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("AR Author with id: %s does not exist", id));
        }
    }

    @Override
    public ARAuthorDTO editAuthor(String id, ARAuthorDTO authorDto) {
        Optional<ARAuthorDAO> authorToEdit = authorRepository.findById(id);
        if(authorToEdit.isPresent()) {
            var author = authorToEdit.get();
            author.setName(authorDto.getName());
            author.setSurname(authorDto.getSurname());
            author.setYearOfDeath(authorDto.getYearOfDeath());
            author.setYearOfBirth(authorDto.getYearOfBirth());
            author.setDescription(authorDto.getDescription());
            return convertToDTO(authorRepository.save(author));
        } else {
            logger.info("AR Author with id: %s does not exist", id);
            throw new ApiException(HttpStatus.NOT_FOUND, String.format("AR Author with id: %s does not exist", id));
        }
    }

    @Override
    public Page<ARAuthorDTO> search(ARAuthorFilterInput filter, Pageable pageable, Sort sort) {
        Page<ARAuthorDAO> page = authorRepository.search(filter, pageable, sort);
        return page.map(this::convertToDTO);
    }
}