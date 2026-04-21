package cz.antik.newsletter.repository.artregional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import cz.antik.newsletter.model.artregional.ARProductFilterInput;
import cz.antik.newsletter.model.artregional.dao.ARProductDAO;

public interface ARProductCustomRepository {
    Page<ARProductDAO> search(ARProductFilterInput filter, Pageable pageable, Sort sort);
}