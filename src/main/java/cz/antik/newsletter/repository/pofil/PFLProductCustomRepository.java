package cz.antik.newsletter.repository.pofil;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Set;

import cz.antik.newsletter.model.pofil.PFLProductFilterInput;
import cz.antik.newsletter.model.pofil.dao.PFLProductDAO;

public interface PFLProductCustomRepository {

    Page<PFLProductDAO> search(PFLProductFilterInput filter, Set<Integer> categoryIds, Pageable pageable);
}
