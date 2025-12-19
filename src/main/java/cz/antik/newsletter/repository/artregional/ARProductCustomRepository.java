package cz.antik.newsletter.repository.artregional;

import cz.antik.newsletter.model.artregional.ARProductFilterInput;
import cz.antik.newsletter.model.artregional.dto.ARProductPageDTO;

public interface ARProductCustomRepository {
    ARProductPageDTO filterProducts(ARProductFilterInput filterInput);
}