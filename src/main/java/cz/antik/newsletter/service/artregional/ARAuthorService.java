package cz.antik.newsletter.service.artregional;

import java.util.List;

import cz.antik.newsletter.model.artregional.dto.ARAuthorDTO;

public interface ARAuthorService {

    List<ARAuthorDTO> getAllAuthors();

    ARAuthorDTO createAuthor(ARAuthorDTO authorDTO);
}