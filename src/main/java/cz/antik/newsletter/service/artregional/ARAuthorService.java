package cz.antik.newsletter.service.artregional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;

import cz.antik.newsletter.model.artregional.ARAuthorFilterInput;
import cz.antik.newsletter.model.artregional.dto.ARAuthorDTO;

public interface ARAuthorService {

    List<ARAuthorDTO> getAllAuthors();

    ARAuthorDTO createAuthor(ARAuthorDTO authorDTO);

    void deleteAuthorById(String id);

    ARAuthorDTO editAuthor(String id, ARAuthorDTO authorDTO);

    Page<ARAuthorDTO> search(ARAuthorFilterInput filter, Pageable pageable, Sort sort);
}