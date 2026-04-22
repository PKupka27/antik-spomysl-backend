package cz.antik.newsletter.repository.artregional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import cz.antik.newsletter.model.artregional.ARMotiveFilterInput;
import cz.antik.newsletter.model.artregional.dao.ARMotiveDAO;

public interface ARMotiveCustomRepository {
    Page<ARMotiveDAO> search(ARMotiveFilterInput filter, Pageable pageable, Sort sort);
}
