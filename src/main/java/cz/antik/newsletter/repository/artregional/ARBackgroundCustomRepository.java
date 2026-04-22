package cz.antik.newsletter.repository.artregional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import cz.antik.newsletter.model.artregional.ARBackgroundFilterInput;
import cz.antik.newsletter.model.artregional.dao.ARBackgroundDAO;

public interface ARBackgroundCustomRepository {
    Page<ARBackgroundDAO> search(ARBackgroundFilterInput filter, Pageable pageable, Sort sort);
}
